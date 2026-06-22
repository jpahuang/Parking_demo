package com.parking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.parking.entity.ParkingLotKpi;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ParkingLotKpiMapper extends BaseMapper<ParkingLotKpi> {

    /**
     * Recent KPI rows for a parking lot within the last N hours.
     */
    @Select("SELECT * FROM p_parking_lot_kpi " +
            "WHERE parking_lot_id = #{lotId} " +
            "AND ts >= DATE_SUB(NOW(), INTERVAL #{hours} HOUR) " +
            "ORDER BY ts ASC")
    List<ParkingLotKpi> recent(@Param("lotId") Long lotId, @Param("hours") Integer hours);
}
