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
public class Room implements Serializable {
    private String roomCode;
    private String hostId;
    @Builder.Default
    private List<Player> players = new ArrayList<>();
    private Game game;
    @Builder.Default
    private int dayDurationSeconds = 120;
    @Builder.Default
    private int nightDurationSeconds = 60;
    @Builder.Default
    private int votingDurationSeconds = 45;
    @Builder.Default
    private Map<String, Integer> votes = new ConcurrentHashMap<>();
}
