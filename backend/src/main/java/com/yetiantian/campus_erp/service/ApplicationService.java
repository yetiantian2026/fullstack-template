package com.yetiantian.campus_erp.service;

import com.yetiantian.campus_erp.domain.Application;
import com.yetiantian.campus_erp.domain.Member;
import com.yetiantian.campus_erp.domain.Project;
import com.yetiantian.campus_erp.domain.State;
import com.yetiantian.campus_erp.dto.ProjectSummary;
import com.yetiantian.campus_erp.exception.ForbiddenException;
import com.yetiantian.campus_erp.repository.ApplicationRepository;
import com.yetiantian.campus_erp.repository.MemberRepository;
import com.yetiantian.campus_erp.repository.ProjectRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ApplicationService {

    @Autowired
    private ProjectRepository projectRepository;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private ApplicationRepository applicationRepository;

    @Transactional
    public Application submit(Long projectId, Long applicantId, String purpose, BigDecimal amount) {
            Member me = currentUser(applicantId);

        if (!"成员".equals(me.getRole()) && !"老师".equals(me.getRole())) {
            throw new ForbiddenException("当前角色不能提交申请");
        }
            if (projectRepository.countMembership(projectId, me.getId()) == 0) {
                throw new ForbiddenException("你不在该项目中");
            }
        Project project = projectRepository.findById(projectId).orElseThrow(() -> new RuntimeException("项目不存在"));
        Member applicant = memberRepository.findById(applicantId).orElseThrow(() -> new RuntimeException("申请人不存在"));

        if (purpose == null || purpose.trim().isEmpty()) {
            throw new RuntimeException("用途不能为空");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("金额必须大于0");
        }
        if (amount.scale() > 2) {
            throw new RuntimeException("金额最多两位小数");
        }

        BigDecimal frozenAmount = sumFrozen(projectId);
        BigDecimal usedAmount = sumUsed(projectId);

        BigDecimal available = project.getTotalAmount()
                .subtract(frozenAmount)
                .subtract(usedAmount);

        if (available.compareTo(amount) < 0) {
            throw new RuntimeException("经费不足");
        }

        if ("老师".equals(me.getRole())
                && projectRepository.countOtherTeachers(projectId, me.getId()) == 0) {
            throw new RuntimeException("项目中没有其他老师可以审批你的申请");
        }

        Application application = new Application();
        application.setProject(project);
        application.setApplicant(applicant);
        application.setPurpose(purpose);
        application.setApplyAmount(amount);
        application.setState(State.PENDING_L1);
        application.setCreatedAt(LocalDateTime.now());

        return applicationRepository.save(application);
    }

    @Transactional
    public Application saveDraft(Long projectId, Long userId, String purpose, BigDecimal amount) {
        Member me = currentUser(userId);
        if (!"成员".equals(me.getRole()) && !"老师".equals(me.getRole())) {
            throw new ForbiddenException("当前角色不能提交申请");
        }
        if (projectRepository.countMembership(projectId, me.getId()) == 0) {
            throw new ForbiddenException("你不在该项目中");
        }
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new RuntimeException("项目不存在"));

        if (purpose == null || purpose.trim().isEmpty()) {
            throw new RuntimeException("用途不能为空");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("金额必须大于0");
        }
        if (amount.scale() > 2) {
            throw new RuntimeException("金额最多两位小数");
        }

        Application app = new Application();
        app.setProject(project);
        app.setApplicant(me);
        app.setPurpose(purpose.trim());
        app.setApplyAmount(amount);
        app.setState(State.DRAFT);
        app.setCreatedAt(LocalDateTime.now());
        return applicationRepository.save(app);
    }

    @Transactional
    public Application submitDraft(Long id, Long userId) {
        Application app = findApplication(id);
        Member me = currentUser(userId);

        if (!me.getId().equals(app.getApplicant().getId())) {
            throw new ForbiddenException("只能提交自己的申请");
        }
        if (app.getState() != State.DRAFT) {
            throw new RuntimeException("只有草稿可以提交");
        }

        Long projectId = app.getProject().getId();
        BigDecimal available = app.getProject().getTotalAmount()
                .subtract(sumFrozen(projectId))
                .subtract(sumUsed(projectId));

        if (available.compareTo(app.getApplyAmount()) < 0) {
            throw new RuntimeException("经费不足");
        }

        if ("老师".equals(me.getRole())
                && projectRepository.countOtherTeachers(app.getProject().getId(), me.getId()) == 0) {
            throw new RuntimeException("项目中没有其他老师可以审批你的申请");
        }

        app.setState(State.PENDING_L1);
        return applicationRepository.save(app);
    }

    private Member currentUser(Long userId) {
        if (userId == null) {
            throw new ForbiddenException("缺少身份信息");
        }
        return memberRepository.findById(userId)
                .orElseThrow(() -> new ForbiddenException("用户不存在"));
    }

    private void requireRole(Member me, String role, String action) {
        if (!role.equals(me.getRole())) {
            throw new ForbiddenException("只有" + role + "可以" + action);
        }
    }

    private Application findApplication(Long id) {
        return applicationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("申请不存在"));
    }

    @Transactional
    public void approve(Long id,Long userId, BigDecimal amount) {
        Application app = findApplication(id);
        Member me = currentUser(userId);
        requireRole(me, "老师", "审批");
        if (me.getId().equals(app.getApplicant().getId())) {
            throw new ForbiddenException("不能审批自己的申请");
        }

        if (app.getState() != State.PENDING_L1) {
            throw new RuntimeException("当前状态不允许审批");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0 || amount.compareTo(app.getApplyAmount()) > 0) {
            throw new RuntimeException("批准金额必须大于0且不能超过申请金额");
        }

        app.setApprovedAmount(amount);
        app.setState(State.APPROVED);
        applicationRepository.save(app);
    }

    @Transactional
    public void settle(Long id, Long userId,BigDecimal actual) {
        Application app = findApplication(id);
        Member me = currentUser(userId);
        requireRole(me, "财务", "结算");

        if (app.getState() != State.APPROVED) {
            throw new RuntimeException("没审批通过不能结算");
        }

        if (actual.compareTo(BigDecimal.ZERO) < 0 || actual.compareTo(app.getApprovedAmount()) > 0) {
            throw new RuntimeException("结算金额不合法");
        }

        app.setActualAmount(actual);
        app.setState(State.SETTLED);
        applicationRepository.save(app);
    }

    @Transactional
    public void reject(Long id,Long userId, String reason) {
        Application app = findApplication(id);
        Member me = currentUser(userId);

        requireRole(me, "老师", "驳回");
        if (me.getId().equals(app.getApplicant().getId())) {
            throw new ForbiddenException("不能驳回自己的申请");
        }
        if (app.getState() != State.PENDING_L1) {
            throw new RuntimeException("当前状态不允许驳回");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new RuntimeException("驳回原因不能为空");
        }

        app.setReason(reason);
        app.setState(State.REJECTED);
        applicationRepository.save(app);
    }

    // 4. 取消
    @Transactional
    public void cancel(Long id, Long userId,String reason) {
        Application app = findApplication(id);
        Member me = currentUser(userId);

        if (!me.getId().equals(app.getApplicant().getId())) {
            throw new ForbiddenException("只能取消自己的申请");
        }
        if (app.getState() != State.PENDING_L1
                && app.getState() != State.APPROVED
                && app.getState() != State.DRAFT) {
            throw new ForbiddenException("当前状态不允许取消");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new RuntimeException("取消原因不能为空");
        }

        app.setReason(reason);
        app.setState(State.CANCELED);
        applicationRepository.save(app);
    }

    public Application get(Long id) {
        return findApplication(id);
    }

    public List<Application> listByProject(Long projectId) {
        return applicationRepository.findByProjectId(projectId);
    }

    public BigDecimal sumFrozen(Long projectId) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Application a : applicationRepository.findByProjectId(projectId)) {
            if (a.getState() == State.PENDING_L1) {
                sum = sum.add(a.getApplyAmount());
            } else if (a.getState() == State.APPROVED) {
                sum = sum.add(a.getApprovedAmount());
            }
        }
        return sum;
    }

    public BigDecimal sumUsed(Long projectId) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Application a : applicationRepository.findByProjectId(projectId)) {
            if (a.getState() == State.SETTLED) {
                sum = sum.add(a.getActualAmount());
            }
        }
        return sum;
    }

    public ProjectSummary summary(Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new RuntimeException("项目不存在"));

        BigDecimal frozen = sumFrozen(projectId);
        BigDecimal used = sumUsed(projectId);
        BigDecimal available = project.getTotalAmount().subtract(frozen).subtract(used);

        return new ProjectSummary(project.getId(), project.getName(),
                project.getTotalAmount(), frozen, used, available);
    }
}