package com.nexusjobs.portal.service;

import com.nexusjobs.portal.model.Application;
import com.nexusjobs.portal.model.Job;
import com.nexusjobs.portal.model.User;
import com.nexusjobs.portal.repository.ApplicationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ApplicationService {

    private final ApplicationRepository applicationRepository;

    @Transactional
    public Application apply(Job job, User seeker, String coverLetter) {
        if (applicationRepository.existsByJobIdAndSeekerId(job.getId(), seeker.getId())) {
            throw new IllegalStateException("Already applied to this job.");
        }
        Application app = Application.builder()
                .job(job)
                .seeker(seeker)
                .coverLetter(coverLetter)
                .status(Application.Status.APPLIED)
                .steps("APPLIED")
                .build();
        return applicationRepository.save(app);
    }

    public List<Application> getBySeeker(Long seekerId) {
        return applicationRepository.findBySeekerId(seekerId);
    }

    public List<Application> getByEmployer(Long employerId) {
        return applicationRepository.findByEmployerId(employerId);
    }

    public List<Application> getByJob(Long jobId) {
        return applicationRepository.findByJobId(jobId);
    }

    public List<Application> getAll() {
        return applicationRepository.findAllOrderByAppliedAtDesc();
    }

    public Optional<Application> findById(Long id) {
        return applicationRepository.findById(id);
    }

    @Transactional
    public Application updateStatus(Long appId, Application.Status newStatus) {
        Application app = applicationRepository.findById(appId)
                .orElseThrow(() -> new IllegalArgumentException("Application not found"));
        app.setStatus(newStatus);
        // Append to steps history
        String steps = app.getSteps();
        if (!steps.contains(newStatus.name())) {
            app.setSteps(steps + "," + newStatus.name());
        }
        return applicationRepository.save(app);
    }

    @Transactional
    public void deleteApplication(Long id) {
        applicationRepository.deleteById(id);
    }

    public boolean hasApplied(Long jobId, Long seekerId) {
        return applicationRepository.existsByJobIdAndSeekerId(jobId, seekerId);
    }

    public long countBySeeker(Long seekerId)  { return applicationRepository.countBySeekerId(seekerId); }
    public long countAll()                    { return applicationRepository.count(); }

    public long countBySeekerAndStatus(Long seekerId, Application.Status status) {
        return applicationRepository.countBySeekerIdAndStatus(seekerId, status);
    }
}
