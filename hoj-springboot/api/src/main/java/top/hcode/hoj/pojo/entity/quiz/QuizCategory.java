package top.hcode.hoj.pojo.entity.quiz;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("quiz_category")
public class QuizCategory {
    @TableId("code")
    private String code;
    private String name;
}
