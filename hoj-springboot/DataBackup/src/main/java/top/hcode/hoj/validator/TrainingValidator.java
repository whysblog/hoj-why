package top.hcode.hoj.validator;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.shiro.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import top.hcode.hoj.common.exception.StatusAccessDeniedException;
import top.hcode.hoj.common.exception.StatusFailException;
import top.hcode.hoj.common.exception.StatusForbiddenException;
import top.hcode.hoj.dao.training.TrainingRegisterEntityService;
import top.hcode.hoj.pojo.entity.training.Training;
import top.hcode.hoj.pojo.entity.training.TrainingRegister;
import top.hcode.hoj.shiro.AccountProfile;
import top.hcode.hoj.utils.Constants;

import javax.annotation.Resource;
import java.util.Objects;

/**
 * @Author: Himit_ZH
 * @Date: 2022/3/21 20:55
 * @Description:
 */
@Component
public class TrainingValidator {

    @Resource
    private TrainingRegisterEntityService trainingRegisterEntityService;

    @Resource
    private top.hcode.hoj.dao.course.CourseLessonEntityService courseLessonEntityService;

    @Resource
    private top.hcode.hoj.dao.course.UserCourseEntityService userCourseEntityService;

    @Resource
    private top.hcode.hoj.dao.course.CourseGroupEntityService courseGroupEntityService;

    @Resource
    private top.hcode.hoj.dao.group.GroupMemberEntityService groupMemberEntityService;

    @Autowired
    private GroupValidator groupValidator;

    @Resource
    private CommonValidator commonValidator;

    public void validateTraining(Training training) throws StatusFailException {
        commonValidator.validateContent(training.getTitle(), "训练标题", 500);
        commonValidator.validateContentLength(training.getDescription(), "训练描述", 65535);
        if (!Objects.equals(training.getAuth(), "Public")
                && !Objects.equals(training.getAuth(), "Private")) {
            throw new StatusFailException("训练的权限类型必须为公开训练(Public)、私有训练(Private)！");
        }
    }

    public void validateTrainingAuth(Training training) throws StatusAccessDeniedException, StatusForbiddenException {
        AccountProfile userRolesVo = (AccountProfile) SecurityUtils.getSubject().getPrincipal();
        validateTrainingAuth(training, userRolesVo);
    }


    public void validateTrainingAuth(Training training, AccountProfile userRolesVo) throws StatusAccessDeniedException, StatusForbiddenException {

        boolean isRoot = SecurityUtils.getSubject().hasRole("root"); // 是否为超级管理员
        boolean isGroupMember = false;

        if (training.getGid() != null) {
            if (userRolesVo == null && !isRoot) {
                throw new StatusAccessDeniedException("请先登录后再访问团队训练！");
            }
            if (userRolesVo != null) {
                isGroupMember = groupValidator.isGroupMember(userRolesVo.getUid(), training.getGid());
            }
            if (!isGroupMember && !isRoot) {
                throw new StatusForbiddenException("对不起，您并非该团队内的成员，无权操作！");
            }
        }

        if (Constants.Training.AUTH_PRIVATE.getValue().equals(training.getAuth())) {

            if (userRolesVo == null) {
                throw new StatusAccessDeniedException("该训练属于私有题单，请先登录以校验权限！");
            }

            boolean isAuthor = training.getAuthor().equals(userRolesVo.getUsername()); // 是否为该私有训练的创建者

            if (isRoot || isAuthor || (training.getGid() != null && groupValidator.isGroupRoot(userRolesVo.getUid(), training.getGid()))) {
                return;
            }

            // 团队内训练，无论是否私有，团队成员均可直接访问（无需额外私有密码注册）
            if (training.getGid() != null && isGroupMember) {
                return;
            }

            // 团队内训练，无论是否私有，团队成员均可直接访问（无需额外私有密码注册）
            if (training.getIsGroup() && isGroupMember) {
                return;
            }

            // 如果三者都不是，需要做注册权限校验
            checkTrainingRegister(training.getId(), userRolesVo.getUid());
        }
    }

    private void checkTrainingRegister(Long tid, String uid) throws StatusAccessDeniedException, StatusForbiddenException {
        QueryWrapper<TrainingRegister> trainingRegisterQueryWrapper = new QueryWrapper<>();
        trainingRegisterQueryWrapper.eq("tid", tid);
        trainingRegisterQueryWrapper.eq("uid", uid);
        TrainingRegister trainingRegister = trainingRegisterEntityService.getOne(trainingRegisterQueryWrapper, false);

        if (trainingRegister == null) {
            if (hasCourseTrainingAccess(tid, uid)) {
                return;
            }
            throw new StatusAccessDeniedException("该训练属于私有，请先使用专属密码注册！");
        }

        if (!trainingRegister.getStatus()) {
            throw new StatusForbiddenException("错误：你已被禁止参加该训练！");
        }
    }

    public boolean isInTrainingOrAdmin(Training training, AccountProfile userRolesVo) throws StatusAccessDeniedException {
        if (Constants.Training.AUTH_PRIVATE.getValue().equals(training.getAuth())) {
            if (userRolesVo == null) {
                throw new StatusAccessDeniedException("该训练属于私有题单，请先登录以校验权限！");
            }
            boolean isRoot = SecurityUtils.getSubject().hasRole("root"); // 是否为超级管理员
            boolean isAuthor = training.getAuthor().equals(userRolesVo.getUsername()); // 是否为该私有训练的创建者


            if (isRoot
                    || isAuthor
                    || (training.getGid() != null && groupValidator.isGroupRoot(userRolesVo.getUid(), training.getGid()))) {
                return true;
            }

            // 如果三者都不是，需要做注册权限校验
            QueryWrapper<TrainingRegister> trainingRegisterQueryWrapper = new QueryWrapper<>();
            trainingRegisterQueryWrapper.eq("tid", training.getId());
            trainingRegisterQueryWrapper.eq("uid", userRolesVo.getUid());
            TrainingRegister trainingRegister = trainingRegisterEntityService.getOne(trainingRegisterQueryWrapper, false);

            if (trainingRegister != null && trainingRegister.getStatus()) {
                return true;
            }
            return hasCourseTrainingAccess(training.getId(), userRolesVo.getUid());

        }
        return true;
    }

    /** 检查用户是否通过已分配/已加入的课程（或试看课时）拥有该题单访问权限 */
    public boolean hasCourseTrainingAccess(Long tid, String uid) {
        if (tid == null || uid == null) return false;
        java.util.List<top.hcode.hoj.pojo.entity.course.CourseLesson> lessons = courseLessonEntityService.list(
                new QueryWrapper<top.hcode.hoj.pojo.entity.course.CourseLesson>().eq("tid", tid));
        if (lessons == null || lessons.isEmpty()) return false;
        java.util.Set<Long> cids = new java.util.HashSet<>();
        for (top.hcode.hoj.pojo.entity.course.CourseLesson l : lessons) {
            if (Boolean.TRUE.equals(l.getFreePreview())) return true;
            if (l.getCid() != null) cids.add(l.getCid());
        }
        if (cids.isEmpty()) return false;
        if (userCourseEntityService.count(
                new QueryWrapper<top.hcode.hoj.pojo.entity.course.UserCourse>()
                        .eq("uid", uid)
                        .in("cid", cids)
                        .and(w -> w.isNull("expire_time").or().gt("expire_time", new java.util.Date()))
        ) > 0) return true;
        if (courseGroupEntityService != null && groupMemberEntityService != null) {
            java.util.List<top.hcode.hoj.pojo.entity.course.CourseGroup> cgs = courseGroupEntityService.list(
                    new QueryWrapper<top.hcode.hoj.pojo.entity.course.CourseGroup>()
                            .in("cid", cids)
                            .and(w -> w.isNull("expire_time").or().gt("expire_time", new java.util.Date())));
            if (cgs != null && !cgs.isEmpty()) {
                java.util.Set<Long> gids = new java.util.HashSet<>();
                for (top.hcode.hoj.pojo.entity.course.CourseGroup cg : cgs) gids.add(cg.getGid());
                return groupMemberEntityService.count(
                        new QueryWrapper<top.hcode.hoj.pojo.entity.group.GroupMember>()
                                .eq("uid", uid).in("gid", gids).ge("auth", 3)) > 0;
            }
        }
        return false;
    }
}
