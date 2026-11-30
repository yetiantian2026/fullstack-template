package com.yetiantian.campus_erp;

import com.yetiantian.campus_erp.domain.Application;
import com.yetiantian.campus_erp.domain.Member;
import com.yetiantian.campus_erp.domain.Project;
import com.yetiantian.campus_erp.domain.State;
import com.yetiantian.campus_erp.exception.ForbiddenException;
import com.yetiantian.campus_erp.repository.ApplicationRepository;
import com.yetiantian.campus_erp.repository.MemberRepository;
import com.yetiantian.campus_erp.repository.ProjectRepository;
import com.yetiantian.campus_erp.service.ApplicationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
public class ApplicationServiceTest {

    @Autowired
    private ApplicationService service;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Member newMember(String name, String role) {
        return memberRepository.save(new Member(name, role));
    }

    private Project newProject(String name, String total) {
        return projectRepository.save(new Project(name, new BigDecimal(total)));
    }

    private void joinProject(Long projectId, Long memberId) {
        jdbcTemplate.update(
                "INSERT INTO project_member (project_id, member_id) VALUES (?, ?)",
                projectId, memberId);
    }

    // ---------- 业务规则 ----------

    @Test
    void 正常审批流程() {
        Project p = newProject("测试项目", "10000");
        Member m = newMember("测试成员", "成员");
        joinProject(p.getId(), m.getId());
        Member t = newMember("测试老师", "老师");

        Application app = service.submit(p.getId(), m.getId(), "买传感器", new BigDecimal("600"));
        assertThat(app.getState()).isEqualTo(State.PENDING_L1);

        service.approve(app.getId(), t.getId(), new BigDecimal("600"));

        Application updated = applicationRepository.findById(app.getId()).orElseThrow();
        assertThat(updated.getState()).isEqualTo(State.APPROVED);
        assertThat(updated.getApprovedAmount()).isEqualByComparingTo("600");
    }

    @Test
    void 驳回后冻结自动释放() {
        Project p = newProject("测试项目", "10000");
        Member m = newMember("测试成员", "成员");
        joinProject(p.getId(), m.getId());
        Member t = newMember("测试老师", "老师");
        Application app = service.submit(p.getId(), m.getId(), "买鼠标", new BigDecimal("100"));

        assertThat(service.sumFrozen(p.getId())).isEqualByComparingTo("100");

        service.reject(app.getId(), t.getId(), "预算不够了");

        assertThat(service.sumFrozen(p.getId())).isEqualByComparingTo("0");
    }

    @Test
    void 结算流程() {
        Project p = newProject("测试项目", "10000");
        Member m = newMember("测试成员", "成员");
        joinProject(p.getId(), m.getId());
        Member t = newMember("测试老师", "老师");
        Member f = newMember("测试财务", "财务");
        Application app = service.submit(p.getId(), m.getId(), "买设备", new BigDecimal("600"));

        service.approve(app.getId(), t.getId(), new BigDecimal("500"));
        service.settle(app.getId(), f.getId(), new BigDecimal("460"));

        Application u = applicationRepository.findById(app.getId()).orElseThrow();
        assertThat(u.getState()).isEqualTo(State.SETTLED);
        assertThat(u.getActualAmount()).isEqualByComparingTo("460");
    }

    @Test
    void 结算超过批准金额要报错() {
        Project p = newProject("测试项目", "10000");
        Member m = newMember("测试成员", "成员");
        joinProject(p.getId(), m.getId());
        Member t = newMember("测试老师", "老师");
        Member f = newMember("测试财务", "财务");
        Application app = service.submit(p.getId(), m.getId(), "买设备", new BigDecimal("600"));
        service.approve(app.getId(), t.getId(), new BigDecimal("500"));

        assertThatThrownBy(() -> service.settle(app.getId(), f.getId(), new BigDecimal("600")))
                .hasMessageContaining("结算金额不合法");
    }

    @Test
    void 结算允许零元() {
        Project p = newProject("零元项目", "1000");
        Member m = newMember("测试成员", "成员");
        joinProject(p.getId(), m.getId());
        Member t = newMember("测试老师", "老师");
        Member f = newMember("测试财务", "财务");
        Application app = service.submit(p.getId(), m.getId(), "测试零元", new BigDecimal("100"));

        service.approve(app.getId(), t.getId(), new BigDecimal("100"));
        service.settle(app.getId(), f.getId(), BigDecimal.ZERO);

        Application u = applicationRepository.findById(app.getId()).orElseThrow();
        assertThat(u.getState()).isEqualTo(State.SETTLED);
        assertThat(u.getActualAmount()).isEqualByComparingTo("0");
    }

    // ---------- 权限规则 ----------

    @Test
    void 成员不能审批() {
        Project p = newProject("权限项目A", "1000");
        Member m = newMember("成员A", "成员");
        joinProject(p.getId(), m.getId());
        Application app = service.submit(p.getId(), m.getId(), "测试", new BigDecimal("100"));

        assertThatThrownBy(() -> service.approve(app.getId(), m.getId(), new BigDecimal("100")))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("只有老师可以审批");
    }

    @Test
    void 老师不能结算() {
        Project p = newProject("权限项目B", "1000");
        Member m = newMember("成员B", "成员");
        joinProject(p.getId(), m.getId());
        Member t = newMember("老师B", "老师");
        Application app = service.submit(p.getId(), m.getId(), "测试", new BigDecimal("100"));

        service.approve(app.getId(), t.getId(), new BigDecimal("100"));

        assertThatThrownBy(() -> service.settle(app.getId(), t.getId(), new BigDecimal("100")))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("只有财务可以结算");
    }

    @Test
    void 非申请人不能取消() {
        Project p = newProject("权限项目C", "1000");
        Member m = newMember("成员C", "成员");
        joinProject(p.getId(), m.getId());
        Member t = newMember("老师C", "老师");
        Application app = service.submit(p.getId(), m.getId(), "测试", new BigDecimal("100"));

        assertThatThrownBy(() -> service.cancel(app.getId(), t.getId(), "越权"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("只能取消自己的申请");
    }

    @Test
    void 财务可以结算() {
        Project p = newProject("权限项目D", "1000");
        Member m = newMember("成员D", "成员");
        joinProject(p.getId(), m.getId());
        Member t = newMember("老师D", "老师");
        Member f = newMember("财务D", "财务");
        Application app = service.submit(p.getId(), m.getId(), "测试", new BigDecimal("100"));

        service.approve(app.getId(), t.getId(), new BigDecimal("100"));
        service.settle(app.getId(), f.getId(), new BigDecimal("80"));

        Application u = applicationRepository.findById(app.getId()).orElseThrow();
        assertThat(u.getState()).isEqualTo(State.SETTLED);
        assertThat(u.getActualAmount()).isEqualByComparingTo("80");
    }

    @Test
    void 老师不能审批自己的申请() {
        Project p = newProject("自审项目", "1000");
        Member t = newMember("自审老师", "老师");
        joinProject(p.getId(), t.getId());

        Application app = service.submit(p.getId(), t.getId(), "买书", new BigDecimal("100"));

        assertThatThrownBy(() -> service.approve(app.getId(), t.getId(), new BigDecimal("100")))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("不能审批自己的申请");
    }

    @Test
    void 草稿不占经费提交后才冻结() {
        Project p = newProject("草稿项目", "1000");
        Member m = newMember("草稿成员", "成员");
        joinProject(p.getId(), m.getId());

        Application app = service.saveDraft(p.getId(), m.getId(), "买书", new BigDecimal("300"));

        assertThat(app.getState()).isEqualTo(State.DRAFT);
        assertThat(service.sumFrozen(p.getId())).isEqualByComparingTo("0");

        service.submitDraft(app.getId(), m.getId());

        assertThat(service.sumFrozen(p.getId())).isEqualByComparingTo("300");
    }
}