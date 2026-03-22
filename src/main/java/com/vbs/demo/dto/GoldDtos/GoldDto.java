package com.vbs.demo.dto.GoldDtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class GoldDto {
    private int userId;
    private double grams;
    private double pricePerGram;
    private double totalAmount;
}