package com.smartrent.service;

import com.smartrent.common.BusinessException;
import com.smartrent.dto.AppointmentCreateDTO;
import com.smartrent.entity.Appointment;
import com.smartrent.entity.House;
import com.smartrent.mapper.AppointmentMapper;
import com.smartrent.mapper.HouseMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AppointmentServiceTest {

    @Test
    void rejectsPastAppointmentTime() {
        AppointmentMapper appointmentMapper = mock(AppointmentMapper.class);
        HouseMapper houseMapper = mock(HouseMapper.class);
        AppointmentService service = new AppointmentService(appointmentMapper, houseMapper);
        AppointmentCreateDTO dto = new AppointmentCreateDTO();
        dto.setHouseId(1L);
        dto.setAppointmentTime("2020-01-01 10:00");

        assertThrows(BusinessException.class, () -> service.create(2L, dto));
    }

    @Test
    void rejectsCancelingCompletedAppointment() {
        AppointmentMapper appointmentMapper = mock(AppointmentMapper.class);
        HouseMapper houseMapper = mock(HouseMapper.class);
        Appointment appointment = new Appointment();
        appointment.setTenantId(2L);
        appointment.setLandlordId(3L);
        appointment.setStatus(Appointment.STATUS_DONE);
        when(appointmentMapper.selectById(1L)).thenReturn(appointment);
        AppointmentService service = new AppointmentService(appointmentMapper, houseMapper);

        assertThrows(BusinessException.class, () -> service.cancel(1L, 2L));
    }
}
