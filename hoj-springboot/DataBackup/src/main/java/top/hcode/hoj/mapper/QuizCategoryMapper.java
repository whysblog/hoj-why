package top.hcode.hoj.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import top.hcode.hoj.pojo.entity.quiz.QuizCategory;

@Mapper
public interface QuizCategoryMapper extends BaseMapper<QuizCategory> {
}
