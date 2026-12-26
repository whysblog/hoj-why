package top.hcode.hoj.controller.admin;

import cn.hutool.json.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import top.hcode.hoj.common.domain.DomainPermissionService;
import top.hcode.hoj.common.result.CommonResult;
import top.hcode.hoj.common.result.ResultStatus;
import top.hcode.hoj.dao.course.CourseEntityService;
import top.hcode.hoj.dao.course.CourseLessonEntityService;
import top.hcode.hoj.dao.course.CourseSectionEntityService;
import top.hcode.hoj.dao.problem.ProblemEntityService;
import top.hcode.hoj.dao.training.TrainingEntityService;
import top.hcode.hoj.dao.training.TrainingProblemEntityService;
import top.hcode.hoj.mapper.QuizPaperItemMapper;
import top.hcode.hoj.mapper.QuizPaperMapper;
import top.hcode.hoj.mapper.QuizQuestionMapper;
import top.hcode.hoj.pojo.entity.course.Course;
import top.hcode.hoj.pojo.entity.course.CourseLesson;
import top.hcode.hoj.pojo.entity.course.CourseSection;
import top.hcode.hoj.pojo.entity.problem.Problem;
import top.hcode.hoj.pojo.entity.quiz.QuizPaper;
import top.hcode.hoj.pojo.entity.quiz.QuizPaperItem;
import top.hcode.hoj.pojo.entity.quiz.QuizQuestion;
import top.hcode.hoj.pojo.entity.training.Training;
import top.hcode.hoj.pojo.entity.training.TrainingProblem;

import javax.annotation.Resource;
import java.util.*;

@RestController
@RequestMapping("/api/admin/domain/copy")
@RequiresAuthentication
public class AdminDomainCopyController {

    @Resource private DomainPermissionService domainPermissionService;
    @Resource private ProblemEntityService problemEntityService;
    @Resource private TrainingEntityService trainingEntityService;
    @Resource private TrainingProblemEntityService trainingProblemEntityService;
    @Resource private CourseEntityService courseEntityService;
    @Resource private CourseSectionEntityService courseSectionEntityService;
    @Resource private CourseLessonEntityService courseLessonEntityService;
    @Resource private QuizQuestionMapper quizQuestionMapper;
    @Resource private QuizPaperMapper quizPaperMapper;
    @Resource private QuizPaperItemMapper quizPaperItemMapper;

    private boolean isDomainRoot(String domainId) {
        if (domainPermissionService.isGlobalRoot()) return true;
        String uid = domainPermissionService.currentUid();
        return DomainPermissionService.ROLE_OWNER.equals(domainPermissionService.getRole(domainId, uid));
    }

    @GetMapping("/list")
    public CommonResult<List<JSONObject>> listSource(
            @RequestParam String sourceDomainId,
            @RequestParam String type,
            @RequestParam(required = false) String keyword) {
        if (!isDomainRoot(sourceDomainId)) {
            return CommonResult.errorResponse("仅默认域超级管理员或该域超级管理员可查看源域资源", ResultStatus.FORBIDDEN);
        }
        String kw = keyword == null ? "" : keyword.trim();
        List<JSONObject> out = new ArrayList<>();
        switch (type.toUpperCase()) {
            case "PROBLEM": {
                QueryWrapper<Problem> qw = new QueryWrapper<Problem>().eq("domain_id", sourceDomainId);
                if (!kw.isEmpty()) qw.and(w -> w.like("title", kw).or().like("problem_id", kw));
                qw.orderByDesc("id").last("limit 100");
                for (Problem p : problemEntityService.list(qw)) {
                    out.add(new JSONObject().set("id", p.getId()).set("code", p.getProblemId()).set("title", p.getTitle()));
                }
                break;
            }
            case "QUIZ": {
                QueryWrapper<QuizQuestion> qw = new QueryWrapper<QuizQuestion>().eq("domain_id", sourceDomainId);
                if (!kw.isEmpty()) qw.and(w -> w.like("title", kw).or().like("description", kw));
                qw.orderByDesc("id").last("limit 100");
                for (QuizQuestion q : quizQuestionMapper.selectList(qw)) {
                    String title = (q.getTitle() != null && !q.getTitle().isEmpty()) ? q.getTitle() : (q.getDescription() == null ? "" : q.getDescription());
                    if (title.length() > 60) title = title.substring(0, 60) + "...";
                    String qType = (q.getQuestionType() != null && q.getQuestionType() == 1) ? "多选" : "单选";
                    out.add(new JSONObject().set("id", q.getId()).set("code", qType).set("title", title));
                }
                break;
            }
            case "QUIZ_PAPER": {
                QueryWrapper<QuizPaper> qw = new QueryWrapper<QuizPaper>().eq("domain_id", sourceDomainId);
                if (!kw.isEmpty()) qw.like("title", kw);
                qw.orderByDesc("id").last("limit 100");
                for (QuizPaper p : quizPaperMapper.selectList(qw)) {
                    out.add(new JSONObject().set("id", p.getId()).set("code", "套卷").set("title", p.getTitle()));
                }
                break;
            }
            case "TRAINING": {
                QueryWrapper<Training> qw = new QueryWrapper<Training>().eq("domain_id", sourceDomainId).eq("is_group", false);
                if (!kw.isEmpty()) qw.like("title", kw);
                qw.orderByDesc("id").last("limit 100");
                for (Training t : trainingEntityService.list(qw)) {
                    out.add(new JSONObject().set("id", t.getId()).set("code", "题单").set("title", t.getTitle()));
                }
                break;
            }
            case "COURSE": {
                QueryWrapper<Course> qw = new QueryWrapper<Course>().eq("domain_id", sourceDomainId);
                if (!kw.isEmpty()) qw.like("title", kw);
                qw.orderByDesc("id").last("limit 100");
                for (Course c : courseEntityService.list(qw)) {
                    out.add(new JSONObject().set("id", c.getId()).set("code", "视频课").set("title", c.getTitle()));
                }
                break;
            }
            default:
                return CommonResult.errorResponse("不支持的资源类型: " + type);
        }
        return CommonResult.successResponse(out);
    }

    @PostMapping("")
    @Transactional(rollbackFor = Exception.class)
    public CommonResult<JSONObject> copy(@RequestBody Map<String, Object> body) {
        String sourceDomainId = String.valueOf(body.getOrDefault("sourceDomainId", "")).trim();
        String targetDomainId = String.valueOf(body.getOrDefault("targetDomainId", "")).trim();
        String type = String.valueOf(body.getOrDefault("type", "")).trim().toUpperCase();
        @SuppressWarnings("unchecked")
        List<Object> rawIds = (List<Object>) body.get("ids");

        if (sourceDomainId.isEmpty() || targetDomainId.isEmpty() || sourceDomainId.equals(targetDomainId)) {
            return CommonResult.errorResponse("源域和目标域不能为空且不能相同");
        }
        if (rawIds == null || rawIds.isEmpty()) {
            return CommonResult.errorResponse("请选择要复制的资源");
        }
        // 当且仅当操作者是默认域超级管理员，或同时是源域和目标域的超级管理员
        if (!domainPermissionService.isGlobalRoot() && !(isDomainRoot(sourceDomainId) && isDomainRoot(targetDomainId))) {
            return CommonResult.errorResponse("无权跨域复制：仅默认域超级管理员，或同时为两个域超级管理员可操作", ResultStatus.FORBIDDEN);
        }

        int copied = 0;
        for (Object o : rawIds) {
            Long id = Long.valueOf(String.valueOf(o));
            switch (type) {
                case "PROBLEM": {
                    Problem src = problemEntityService.getById(id);
                    if (src == null || !sourceDomainId.equals(src.getDomainId())) continue;
                    src.setId(null);
                    src.setDomainId(targetDomainId);
                    String basePid = targetDomainId.toUpperCase() + "-" + src.getProblemId();
                    String newPid = basePid;
                    int suffix = 1;
                    while (problemEntityService.count(new QueryWrapper<Problem>().eq("problem_id", newPid)) > 0) {
                        newPid = basePid + "_" + (suffix++);
                    }
                    src.setProblemId(newPid);
                    src.setGmtCreate(null);
                    src.setGmtModified(null);
                    problemEntityService.save(src);
                    copied++;
                    break;
                }
                case "QUIZ": {
                    QuizQuestion src = quizQuestionMapper.selectById(id);
                    if (src == null || !sourceDomainId.equals(src.getDomainId())) continue;
                    src.setId(null);
                    src.setDomainId(targetDomainId);
                    src.setGmtCreate(null);
                    src.setGmtModified(null);
                    quizQuestionMapper.insert(src);
                    copied++;
                    break;
                }
                case "QUIZ_PAPER": {
                    QuizPaper src = quizPaperMapper.selectById(id);
                    if (src == null || !sourceDomainId.equals(src.getDomainId())) continue;
                    List<QuizPaperItem> items = quizPaperItemMapper.selectList(
                            new QueryWrapper<QuizPaperItem>().eq("paper_id", src.getId()).orderByAsc("sort_order", "id"));
                    src.setId(null);
                    src.setDomainId(targetDomainId);
                    src.setGmtCreate(null);
                    src.setGmtModified(null);
                    quizPaperMapper.insert(src);
                    for (QuizPaperItem it : items) {
                        Long newQid = it.getQuestionId();
                        if (newQid != null && ("quiz".equalsIgnoreCase(it.getItemType()) || it.getItemType() == null)) {
                            QuizQuestion origQ = quizQuestionMapper.selectById(newQid);
                            if (origQ != null) {
                                origQ.setId(null);
                                origQ.setDomainId(targetDomainId);
                                origQ.setGmtCreate(null);
                                origQ.setGmtModified(null);
                                quizQuestionMapper.insert(origQ);
                                newQid = origQ.getId();
                            }
                        }
                        it.setId(null);
                        it.setPaperId(src.getId());
                        it.setQuestionId(newQid);
                        quizPaperItemMapper.insert(it);
                    }
                    copied++;
                    break;
                }
                case "TRAINING": {
                    Training src = trainingEntityService.getById(id);
                    if (src == null || !sourceDomainId.equals(src.getDomainId())) continue;
                    List<TrainingProblem> tps = trainingProblemEntityService.list(
                            new QueryWrapper<TrainingProblem>().eq("tid", src.getId()));
                    src.setId(null);
                    src.setDomainId(targetDomainId);
                    src.setGmtCreate(null);
                    src.setGmtModified(null);
                    trainingEntityService.save(src);
                    for (TrainingProblem tp : tps) {
                        tp.setId(null);
                        tp.setTid(src.getId());
                        trainingProblemEntityService.save(tp);
                    }
                    copied++;
                    break;
                }
                case "COURSE": {
                    Course src = courseEntityService.getById(id);
                    if (src == null || !sourceDomainId.equals(src.getDomainId())) continue;
                    List<CourseSection> secs = courseSectionEntityService.list(
                            new QueryWrapper<CourseSection>().eq("cid", src.getId()).orderByAsc("`rank`", "id"));
                    List<CourseLesson> less = courseLessonEntityService.list(
                            new QueryWrapper<CourseLesson>().eq("cid", src.getId()).orderByAsc("`rank`", "id"));
                    src.setId(null);
                    src.setDomainId(targetDomainId);
                    src.setGmtCreate(null);
                    src.setGmtModified(null);
                    courseEntityService.save(src);
                    Map<Long, Long> secMap = new HashMap<>();
                    for (CourseSection s : secs) {
                        Long oldSid = s.getId();
                        s.setId(null);
                        s.setCid(src.getId());
                        courseSectionEntityService.save(s);
                        secMap.put(oldSid, s.getId());
                    }
                    for (CourseLesson l : less) {
                        l.setId(null);
                        l.setCid(src.getId());
                        l.setSid(secMap.getOrDefault(l.getSid(), null));
                        l.setLiveStreamKey(null);
                        courseLessonEntityService.save(l);
                    }
                    copied++;
                    break;
                }
                default:
                    break;
            }
        }
        return CommonResult.successResponse(new JSONObject().set("copied", copied));
    }
}
