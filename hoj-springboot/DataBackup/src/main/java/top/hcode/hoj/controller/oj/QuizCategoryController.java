package top.hcode.hoj.controller.oj;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import top.hcode.hoj.annotation.AnonApi;
import top.hcode.hoj.common.result.CommonResult;
import top.hcode.hoj.mapper.QuizCategoryMapper;
import top.hcode.hoj.pojo.entity.quiz.QuizCategory;
import java.util.List;

@RestController
public class QuizCategoryController {
    @Autowired private QuizCategoryMapper categoryMapper;

    @GetMapping("/api/quiz/category")
    @AnonApi
    public CommonResult<List<QuizCategory>> list() {
        return CommonResult.successResponse(categoryMapper.selectList(
                new QueryWrapper<QuizCategory>().orderByAsc("name")));
    }
}
