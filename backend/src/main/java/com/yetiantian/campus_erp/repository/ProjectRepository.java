package com.yetiantian.campus_erp.repository;
import com.yetiantian.campus_erp.domain.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    @Query(value = "SELECT COUNT(*) FROM project_member WHERE project_id = :projectId AND member_id = :memberId",
            nativeQuery = true)
    int countMembership(@Param("projectId") Long projectId, @Param("memberId") Long memberId);

    @Query(value = "SELECT p.* FROM project p " +
            "JOIN project_member pm ON p.id = pm.project_id " +
            "WHERE pm.member_id = :memberId", nativeQuery = true)
    List<Project> findByMemberId(@Param("memberId") Long memberId);

    @Query(value = "SELECT COUNT(*) FROM project_member pm " +
            "JOIN member m ON pm.member_id = m.id " +
            "WHERE pm.project_id = :projectId AND m.role = '老师' AND m.id <> :excludeId",
            nativeQuery = true)
    int countOtherTeachers(@Param("projectId") Long projectId, @Param("excludeId") Long excludeId);
}

