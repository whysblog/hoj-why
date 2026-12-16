package top.hcode.hoj.manager.course;

import org.apache.shiro.authz.annotation.Logical;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.apache.shiro.authz.annotation.RequiresRoles;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.util.ThreadContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import top.hcode.hoj.common.exception.StatusFailException;
import top.hcode.hoj.controller.admin.AdminCourseController;
import top.hcode.hoj.dao.course.UserCourseEntityService;
import top.hcode.hoj.dao.user.impl.UserRoleEntityServiceImpl;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CourseAdminRoleTest {
    private Subject subject;
    private CourseManager manager;
    private UserCourseEntityService enrollments;

    @BeforeEach
    void setup() {
        subject = mock(Subject.class);
        ThreadContext.bind(subject);
        manager = new CourseManager();
        enrollments = mock(UserCourseEntityService.class);
        ReflectionTestUtils.setField(manager, "userCourseService", enrollments);
    }

    @AfterEach
    void cleanup() {
        ThreadContext.remove();
    }

    @Test
    void courseAdminCanPreviewWithoutEnrollmentButIsNotGeneralAdmin() throws Exception {
        when(subject.hasRole("course_admin")).thenReturn(true);
        assertTrue(CourseManager.isCourseAdmin());
        assertFalse(CourseManager.isGeneralAdmin());
        assertTrue(manager.hasAccess(1L, "teacher"));
        verifyNoInteractions(enrollments);
        assertThrows(StatusFailException.class,
                () -> new AdminCourseManager().createTraining("Private training", null));
    }

    @Test
    void regularUserStillNeedsEnrollment() {
        assertFalse(CourseManager.isCourseAdmin());
        assertFalse(manager.hasAccess(1L, "student"));
        verify(enrollments).count(any());
    }

    @Test
    void existingAdminsKeepCourseAccess() {
        for (String role : Arrays.asList("root", "admin", "problem_admin")) {
            reset(subject);
            when(subject.hasRole(role)).thenReturn(true);
            assertTrue(CourseManager.isCourseAdmin());
            assertTrue(CourseManager.isGeneralAdmin());
            assertTrue(manager.hasAccess(1L, "teacher"));
        }
    }

    @Test
    void managementControllerRequiresAuthenticatedCourseOrExistingAdminRole() {
        assertNotNull(AdminCourseController.class.getAnnotation(RequiresAuthentication.class));
        RequiresRoles roles = AdminCourseController.class.getAnnotation(RequiresRoles.class);
        assertEquals(Logical.OR, roles.logical());
        assertArrayEquals(new String[]{"root", "admin", "problem_admin", "course_admin"}, roles.value());
    }

    @Test
    void roleChangeMessagesSupportPromotionAndDemotion() {
        UserRoleEntityServiceImpl service = new UserRoleEntityServiceImpl();
        assertTrue(service.getAuthChangeContent(1002, 1011).contains("视频课程管理员"));
        assertTrue(service.getAuthChangeContent(1011, 1002).contains("Video Course Administrator"));
    }
}
