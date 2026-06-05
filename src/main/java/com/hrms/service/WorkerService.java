package com.hrms.service;

import com.hrms.dto.request.WorkerRequest;
import com.hrms.entity.Worker;
import com.hrms.exception.BusinessException;
import com.hrms.exception.ErrorCode;
import com.hrms.repository.WorkerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class WorkerService {

    private final WorkerRepository workerRepository;
    private final RedisAttendanceService redisAttendanceService;

    public WorkerService(WorkerRepository workerRepository,
                         RedisAttendanceService redisAttendanceService) {
        this.workerRepository = workerRepository;
        this.redisAttendanceService = redisAttendanceService;
    }

    @Transactional
    public Worker createWorker(WorkerRequest request) {
        if (workerRepository.existsByPhone(request.getPhone())) {
            throw new BusinessException(ErrorCode.WORKER_PHONE_EXISTS,
                    "A worker with phone " + request.getPhone() + " already exists");
        }
        Worker worker = Worker.builder()
                .name(request.getName())
                .phone(request.getPhone())
                .designation(request.getDesignation())
                .dailyWageRate(request.getDailyWageRate())
                .active(true)
                .build();
        return workerRepository.save(worker);
    }

    @Transactional
    public Worker updateWorker(Long id, WorkerRequest request) {
        Worker worker = workerRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.WORKER_NOT_FOUND,
                        "Worker not found: " + id));

        worker.setName(request.getName());
        worker.setDesignation(request.getDesignation());
        worker.setDailyWageRate(request.getDailyWageRate());
        Worker saved = workerRepository.save(worker);

        // Invalidate active worker cache so stale name/designation/wage is not served
        redisAttendanceService.invalidateWorkerCache(id);

        return saved;
    }

    @Transactional
    public void deactivateWorker(Long id) {
        Worker worker = workerRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.WORKER_NOT_FOUND,
                        "Worker not found: " + id));
        worker.setActive(false);
        workerRepository.save(worker);
        redisAttendanceService.invalidateWorkerCache(id);
    }

    @Transactional(readOnly = true)
    public Worker getWorker(Long id) {
        return workerRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.WORKER_NOT_FOUND,
                        "Worker not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<Worker> getAllWorkers() {
        return workerRepository.findAll();
    }
}
