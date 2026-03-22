package com.vbs.demo.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Displaydto {
    int id;           // ← ADD
    String name;      // ← ADD
    String username;
    String email;     // ← ADD
    double balance;
    String role;      // ← ADD
}