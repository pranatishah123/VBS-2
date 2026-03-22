package com.vbs.demo.dto.FDdtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class FdActionDto {
    int fdId;
    String rejectionReason;
}
