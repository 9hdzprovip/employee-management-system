package com.example.Employee_management_system.dto;

import java.util.List;

public record MyLeaveDTO(LeaveBalanceDTO balance, List<LeaveRequestDTO> requests) {
}
