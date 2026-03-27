package com.mafia.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRoomRequest {
    private String username;
    private Integer dayDuration;
    private Integer nightDuration;
    private Integer votingDuration;
}
