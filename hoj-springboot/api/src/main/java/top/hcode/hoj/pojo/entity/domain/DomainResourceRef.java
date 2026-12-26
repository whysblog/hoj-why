package top.hcode.hoj.pojo.entity.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.Date;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("domain_resource_ref")
public class DomainResourceRef implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String domainId;
    private String resourceType;
    private Long resourceId;
    private String addedBy;
    @TableField(fill = FieldFill.INSERT)
    private Date gmtCreate;
}
