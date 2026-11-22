package com.elibrary.catalog.interfaces;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 调整电子书有限授权席位的管理端输入。 */
@Getter
@Setter
@NoArgsConstructor
public class CapacityRequest {
    @Min(0)
    @Max(100000)
    private int licensedSeats;
}
