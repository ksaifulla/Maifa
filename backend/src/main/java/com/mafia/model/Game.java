package com.mafia.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Game implements Serializable {
    @Builder.Default
    private GamePhase phase = GamePhase.WAITING;
    @Builder.Default
    private int dayNumber = 0;
    private String mafiaKillTarget;
    private String doctorProtectTarget;
    private Question currentQuestion;
    private List<Player> alivePlayers;
    @Builder.Default
    private Map<String, String> playerAnswers = new ConcurrentHashMap<>();
    @Builder.Default
    private Map<String, String> votes = new ConcurrentHashMap<>();
    private String winner;
    private List<String> deathRecord;
    private List<String> protectedRecord;
}
