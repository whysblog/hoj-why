package top.hcode.hoj.manager.course;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.mockito.ArgumentCaptor;
import org.apache.shiro.authz.annotation.Logical;
import org.apache.shiro.authz.UnauthorizedException;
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
import top.hcode.hoj.dao.course.CourseEntityService;
import top.hcode.hoj.pojo.entity.course.Course;
import top.hcode.hoj.shiro.AccountProfile;
import top.hcode.hoj.dao.user.impl.UserRoleEntityServiceImpl;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CourseAdminRoleTest {
    private Subject subject;
    private CourseManager manager;
    private UserCourseEntityService enrollments;
    private CourseEntityService courses;
    private AdminCourseManager admin;
    private Course own;
    private Course other;

    @BeforeEach
    void setup() {
        subject = mock(Subject.class);
        ThreadContext.bind(subject);
        manager = new CourseManager();
        enrollments = mock(UserCourseEntityService.class);
        ReflectionTestUtils.setField(manager, "userCourseService", enrollments);
        courses = mock(CourseEntityService.class);
        ReflectionTestUtils.setField(manager, "courseService", courses);
        admin = new AdminCourseManager();
        ReflectionTestUtils.setField(admin, "courseService", courses);
        AccountProfile profile = new AccountProfile();
        profile.setUid("teacher");
        when(subject.getPrincipal()).thenReturn(profile);
        own = new Course().setId(1L).setOwnerUid("teacher").setTitle("Own")
                .setReviewStatus(CourseManager.PENDING).setReviewVersion(1L).setStatus(false);
        other = new Course().setId(2L).setOwnerUid("another").setTitle("Other")
                .setReviewStatus(CourseManager.APPROVED).setReviewVersion(1L).setStatus(true);
        when(courses.getById(1L)).thenReturn(own);
        when(courses.getById(2L)).thenReturn(other);
        when(courses.getOne(any())).thenReturn(own);
        when(courses.saveOrUpdate(any(Course.class))).thenReturn(true);
        when(courses.updateById(any(Course.class))).thenReturn(true);
    }

    @AfterEach
    void cleanup() {
        ThreadContext.remove();
    }

    @Test
    void courseAdminCanPreviewOwnOnlyAndOtherCourseRequiresEnrollment() throws Exception {
        when(subject.hasRole("course_admin")).thenReturn(true);
        assertTrue(CourseManager.canManage(own));
        assertFalse(CourseManager.canManage(other));
        assertFalse(CourseManager.isGeneralAdmin());
        assertTrue(manager.hasAccess(1L, "teacher"));
        verifyNoInteractions(enrollments);
        assertFalse(manager.hasAccess(2L, "teacher"));
        when(enrollments.count(any())).thenReturn(1);
        assertTrue(manager.hasAccess(2L, "teacher"));
        assertThrows(StatusFailException.class,
                () -> admin.createTraining("Private training", null));
    }

    @Test
    void regularUserCannotPreviewUnpublishedEvenWithEnrollment() {
        when(enrollments.count(any())).thenReturn(1);
        assertFalse(manager.hasAccess(1L, "teacher"));
        assertTrue(manager.hasAccess(2L, "teacher"));
        assertFalse(CourseManager.canManage(own));
    }

    @Test
    void existingAdminsKeepCourseAccess() {
        for (String role : Arrays.asList("root", "admin", "problem_admin")) {
            reset(subject);
            when(subject.hasRole(role)).thenReturn(true);
            assertTrue(CourseManager.canManage(own));
            assertTrue(CourseManager.canManage(other));
            assertTrue(manager.hasAccess(1L, "teacher"));
        }
    }

    @Test
    void scopedManagementListFiltersByCurrentOwnerUid() {
        when(subject.hasRole("course_admin")).thenReturn(true);
        when(courses.list(any())).thenReturn(Collections.singletonList(own));
        assertEquals(Collections.singletonList(own), admin.list());
        ArgumentCaptor<QueryWrapper> query = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(courses).list(query.capture());
        assertTrue(query.getValue().getSqlSegment().contains("owner_uid"));
        assertTrue(query.getValue().getParamNameValuePairs().containsValue("teacher"));
    }

    @Test
    void otherOwnersPendingCourseCannotBeOpenedEvenWithEnrollment() {
        when(subject.hasRole("course_admin")).thenReturn(true);
        own.setOwnerUid("another").setStatus(true); // even an inconsistent database row must remain hidden
        when(enrollments.count(any())).thenReturn(1);
        assertFalse(manager.hasAccess(1L, "teacher"));
        assertThrows(StatusFailException.class, () -> manager.getCourseDetail(1L));
    }

    @Test
    void forgedOwnerOrApprovalDoesNotBypassCreationReview() throws Exception {
        when(subject.hasRole("course_admin")).thenReturn(true);
        Course saved = admin.save(new Course().setTitle("New").setOwnerUid("another")
                .setReviewStatus(CourseManager.APPROVED).setReviewVersion(99L).setStatus(true));
        assertEquals("teacher", saved.getOwnerUid());
        assertEquals(CourseManager.PENDING, saved.getReviewStatus());
        assertEquals(Long.valueOf(1), saved.getReviewVersion());
        assertFalse(saved.getStatus());
    }

    @Test
    void otherCoursesCannotBeEditedEvenWithForgedOwnership() {
        when(subject.hasRole("course_admin")).thenReturn(true);
        when(courses.getOne(any())).thenReturn(other);
        assertThrows(UnauthorizedException.class, () -> admin.save(new Course().setId(2L).setOwnerUid("teacher")));
        assertThrows(UnauthorizedException.class, () -> admin.delete(2L));
        assertThrows(UnauthorizedException.class, () -> admin.getOutline(2L));
        assertThrows(UnauthorizedException.class, () -> admin.saveOutline(2L, Collections.emptyList()));
        assertThrows(UnauthorizedException.class, () -> admin.members(2L));
        assertThrows(UnauthorizedException.class, () -> admin.assign(2L, Collections.singletonList("u"), null));
        assertThrows(UnauthorizedException.class, () -> admin.revoke(2L, "u"));
        assertThrows(UnauthorizedException.class, () -> admin.setStatus(2L, true));
        verify(courses, never()).saveOrUpdate(any(Course.class));
        verify(courses, never()).updateById(any(Course.class));
    }

    @Test
    void onlyRootCanReviewAndApprovalIsBoundToRevision() throws Exception {
        when(subject.hasRole("course_admin")).thenReturn(true);
        assertThrows(StatusFailException.class, () -> admin.setStatus(1L, true));
        assertThrows(UnauthorizedException.class, () -> admin.review(1L, 1L, true));
        when(subject.hasRole("admin")).thenReturn(true);
        assertThrows(UnauthorizedException.class, () -> admin.review(1L, 1L, true));
        assertThrows(StatusFailException.class, () -> admin.setStatus(1L, true));
        when(subject.hasRole("root")).thenReturn(true);
        assertThrows(StatusFailException.class, () -> admin.review(1L, 0L, true));
        admin.review(1L, 1L, true);
        assertEquals(CourseManager.APPROVED, own.getReviewStatus());
        assertFalse(own.getStatus());
        when(subject.hasRole("root")).thenReturn(false);
        when(subject.hasRole("admin")).thenReturn(false);
        admin.setStatus(1L, true);
        assertTrue(CourseManager.isPublished(own));
        admin.save(new Course().setId(1L).setTitle("Changed").setStatus(true));
        assertFalse(CourseManager.isPublished(own));
        assertEquals(CourseManager.PENDING, own.getReviewStatus());
        assertEquals(Long.valueOf(2L), own.getReviewVersion());
    }

    @Test
    void rejectedCourseCannotBePublishedUntilEditedAndReviewedAgain() throws Exception {
        when(subject.hasRole("root")).thenReturn(true);
        admin.review(1L, 1L, false);
        assertEquals(CourseManager.REJECTED, own.getReviewStatus());
        assertFalse(CourseManager.isPublished(own));
        assertThrows(StatusFailException.class, () -> admin.setStatus(1L, true));
        when(subject.hasRole("root")).thenReturn(false);
        when(subject.hasRole("course_admin")).thenReturn(true);
        admin.save(new Course().setId(1L).setTitle("Fixed"));
        assertEquals(CourseManager.PENDING, own.getReviewStatus());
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
