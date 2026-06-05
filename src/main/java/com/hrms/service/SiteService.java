package com.hrms.service;

import com.hrms.dto.request.SiteRequest;
import com.hrms.entity.Site;
import com.hrms.exception.BusinessException;
import com.hrms.exception.ErrorCode;
import com.hrms.repository.SiteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SiteService {

    private final SiteRepository siteRepository;

    public SiteService(SiteRepository siteRepository) {
        this.siteRepository = siteRepository;
    }

    @Transactional
    public Site createSite(SiteRequest request) {
        Site site = Site.builder()
                .name(request.getName())
                .location(request.getLocation())
                .active(true)
                .build();
        return siteRepository.save(site);
    }

    @Transactional(readOnly = true)
    public Site getSite(Long id) {
        return siteRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_FOUND,
                        "Site not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<Site> getAllSites() {
        return siteRepository.findAll();
    }

    @Transactional
    public void deactivateSite(Long id) {
        Site site = siteRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.SITE_NOT_FOUND,
                        "Site not found: " + id));
        site.setActive(false);
        siteRepository.save(site);
    }
}
