package top.hcode.hoj.controller.admin;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.shiro.authz.annotation.Logical;
import org.apache.shiro.authz.annotation.RequiresAuthentication;
import org.apache.shiro.authz.annotation.RequiresRoles;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import top.hcode.hoj.common.result.CommonResult;
import top.hcode.hoj.mapper.QuizCategoryMapper;
import top.hcode.hoj.mapper.QuizPaperMapper;
import top.hcode.hoj.mapper.QuizQuestionMapper;
import top.hcode.hoj.pojo.entity.quiz.QuizCategory;
import top.hcode.hoj.pojo.entity.quiz.QuizPaper;
import top.hcode.hoj.pojo.entity.quiz.QuizQuestion;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/quiz/category")
public class AdminQuizCategoryController {
    @Autowired private QuizCategoryMapper categoryMapper;
    @Autowired private QuizQuestionMapper questionMapper;
    @Autowired private QuizPaperMapper paperMapper;

    @GetMapping("")
    @RequiresAuthentication
    @RequiresRoles(value = {"root", "admin", "problem_admin"}, logical = Logical.OR)
    public CommonResult<List<QuizCategory>> list() {
        return CommonResult.successResponse(categoryMapper.selectList(
                new QueryWrapper<QuizCategory>().orderByAsc("name")));
    }

    @PostMapping("")
    @RequiresAuthentication
    @RequiresRoles(value = {"root", "admin", "problem_admin"}, logical = Logical.OR)
    public CommonResult<String> create(@RequestBody QuizCategory body) {
        if (body == null || StrUtil.isBlank(body.getName())) return CommonResult.errorResponse("分类名称不能为空");
        String name = body.getName().trim();
        if (name.length() > 32) return CommonResult.errorResponse("分类名称不能超过32字");
        if (categoryMapper.selectCount(new QueryWrapper<QuizCategory>().eq("name", name)) > 0)
            return CommonResult.errorResponse("分类名称已存在");
        String code = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        QuizCategory row = new QuizCategory().setCode(code).setName(name);
        categoryMapper.insert(row);
        return CommonResult.successResponse(code);
    }

    @PutMapping("")
    @RequiresAuthentication
    @RequiresRoles(value = {"root", "admin", "problem_admin"}, logical = Logical.OR)
    public CommonResult<Void> update(@RequestBody QuizCategory body) {
        if (body == null || StrUtil.isBlank(body.getCode()) || StrUtil.isBlank(body.getName()))
            return CommonResult.errorResponse("分类信息不完整");
        String name = body.getName().trim();
        if (name.length() > 32) return CommonResult.errorResponse("分类名称不能超过32字");
        if (categoryMapper.selectCount(new QueryWrapper<QuizCategory>().eq("name", name).ne("code", body.getCode())) > 0)
            return CommonResult.errorResponse("分类名称已存在");
        QuizCategory row = categoryMapper.selectById(body.getCode());
        if (row == null) return CommonResult.errorResponse("分类不存在");
        row.setName(name);
        categoryMapper.updateById(row);
        return CommonResult.successResponse();
    }

    @DeleteMapping("")
    @RequiresAuthentication
    @RequiresRoles(value = {"root", "admin", "problem_admin"}, logical = Logical.OR)
    public CommonResult<Void> delete(@RequestParam("code") String code) {
        if ("cpp".equals(code) || "python".equals(code))
            return CommonResult.errorResponse("内置分类不可删除");
        if (questionMapper.selectCount(new QueryWrapper<QuizQuestion>().eq("lang_category", code)) > 0
                || paperMapper.selectCount(new QueryWrapper<QuizPaper>().eq("lang_category", code)) > 0)
            return CommonResult.errorResponse("该分类仍被客观题或套卷使用，请先调整关联内容");
        if (categoryMapper.deleteById(code) == 0) return CommonResult.errorResponse("分类不存在");
        return CommonResult.successResponse();
    }
}
