package com.hrms.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hrms.dto.response.ActiveWorkerDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// LF-202: All Redis operations wrapped in try-catch.
// If Redis is down, methods return safe defaults so the caller falls back to DB or skips caching.
@Service
public class RedisAttendanceService {

    private static final Logger log = LoggerFactory.getLogger(RedisAttendanceService.class);
    private static final String KEY_PREFIX = "active_worker:";
    private static final String INDEX_KEY = "active_workers_index";
    // LF: 16-hour TTL as safety net — expired entries auto-removed even if clock-out was missed
    private static final Duration TTL_16H = Duration.ofHours(16);

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisAttendanceService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    public void addActiveWorker(ActiveWorkerDto dto) {
        try {
            String key = KEY_PREFIX + dto.getWorkerId();
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(dto), TTL_16H);
            redisTemplate.opsForSet().add(INDEX_KEY, dto.getWorkerId().toString());
        } catch (Exception ex) {
            log.warn("Redis clock-in cache failed for worker {}: {}", dto.getWorkerId(), ex.getMessage());
        }
    }

    public void removeActiveWorker(Long workerId) {
        try {
            redisTemplate.delete(KEY_PREFIX + workerId);
            redisTemplate.opsForSet().remove(INDEX_KEY, workerId.toString());
        } catch (Exception ex) {
            log.warn("Redis clock-out cache removal failed for worker {}: {}", workerId, ex.getMessage());
        }
    }

    public void invalidateWorkerCache(Long workerId) {
        removeActiveWorker(workerId);
    }

    public List<ActiveWorkerDto> getAllActiveWorkers() {
        List<ActiveWorkerDto> result = new ArrayList<>();
        try {
            Set<Object> ids = redisTemplate.opsForSet().members(INDEX_KEY);
            if (ids == null || ids.isEmpty()) return result;

            for (Object idObj : ids) {
                String key = KEY_PREFIX + idObj;
                Object value = redisTemplate.opsForValue().get(key);
                if (value == null) {
                    // TTL expired — clean up stale index entry
                    redisTemplate.opsForSet().remove(INDEX_KEY, idObj);
                    continue;
                }
                try {
                    result.add(objectMapper.readValue(value.toString(), ActiveWorkerDto.class));
                } catch (Exception parseEx) {
                    log.warn("Failed to parse cached worker entry for id {}", idObj);
                }
            }
        } catch (Exception ex) {
            log.warn("Redis getAllActiveWorkers failed: {}", ex.getMessage());
        }
        return result;
    }

    public boolean isWorkerActive(Long workerId) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(KEY_PREFIX + workerId));
        } catch (Exception ex) {
            log.warn("Redis isWorkerActive check failed for worker {}: {}", workerId, ex.getMessage());
            return false;
        }
    }
}
