package com.mafia.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Player implements Serializable {
    private String id;
    private String username;
    private String sessionId;
    private Role role;
    private boolean alive;
    private boolean hasActed;
    private String lastProtectedPlayerId;
    private String answer;
}
