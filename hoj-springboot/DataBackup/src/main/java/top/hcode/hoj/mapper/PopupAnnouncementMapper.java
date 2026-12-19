package top.hcode.hoj.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.stereotype.Repository;
import top.hcode.hoj.pojo.entity.common.PopupAnnouncement;

@Mapper
@Repository
public interface PopupAnnouncementMapper extends BaseMapper<PopupAnnouncement> {
}
