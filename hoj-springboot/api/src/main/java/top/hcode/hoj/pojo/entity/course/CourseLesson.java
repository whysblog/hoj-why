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
public class CourseLesson implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long cid;
    private Long sid;
    private String title;
    private String videoUrl;
    private String content;
    private String resources;
    private Long tid;
    private Boolean freePreview;
    private Boolean isLive;
    private Integer liveStatus;
    private Date liveStartTime;
    private String liveStreamKey;
    private String liveUrl;
    @TableField("`rank`")
    private Integer rank;}
