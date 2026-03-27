package com.mafia.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NightActionRequest {
    private String roomCode;
    private String playerId;
    private String targetId;
    private String actionType;
}
