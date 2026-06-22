package com.parking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.parking.entity.ParkingLotLiveState;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ParkingLotLiveStateMapper extends BaseMapper<ParkingLotLiveState> {

    @Select("SELECT * FROM parking_lot_live_state WHERE parking_lot_id IN (${ids})")
    List<ParkingLotLiveState> selectByIds(@Param("ids") String ids);
}
