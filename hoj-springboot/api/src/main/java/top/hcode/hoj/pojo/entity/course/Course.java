package top.hcode.hoj.pojo.entity.course;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.Date;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
public class Course implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String title;
    private String description;
    private String cover;
    private String teacher;
    private String level;
    private Integer price;
    private String accessType;
    private Boolean status;
    // 所有者与审核元数据只由服务端设置。
    private String ownerUid;
    private String reviewStatus;
    private Long reviewVersion;
    @TableField("`rank`")
    private Integer rank;
    @TableField(fill = FieldFill.INSERT)
    private Date gmtCreate;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date gmtModified;
    private String domainId;
}
