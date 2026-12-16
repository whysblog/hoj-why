package top.hcode.hoj.pojo.entity.course;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@TableName("course_manager_grant")
@Accessors(chain = true)
public class CourseManagerGrant {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long cid;
    private String uid;
    private String grantedBy;
}
