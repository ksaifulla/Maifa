package com.mafia.controller;

import com.mafia.dto.*;
import com.mafia.model.Room;
import com.mafia.service.GameService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class GameController {
    
    private final GameService gameService;
    
    @PostMapping("/api/rooms")
    public Room createRoom(@RequestBody CreateRoomRequest request) {
        return gameService.createRoom(request);
    }
    
    @PostMapping("/api/rooms/join")
    public Room joinRoom(@RequestBody JoinRoomRequest request) {
        return gameService.joinRoom(request);
    }
    
    @GetMapping("/api/rooms/{roomCode}")
    public Room getRoom(@PathVariable String roomCode) {
        return gameService.getFullGameState(roomCode);
    }
    
    @GetMapping("/api/rooms/{roomCode}/state/{playerId}")
    public Map<String, Object> getPlayerState(@PathVariable String roomCode, @PathVariable String playerId) {
        return gameService.getPlayerState(roomCode, playerId);
    }
    
    @PostMapping("/api/rooms/{roomCode}/start")
    public Map<String, Object> startGame(@PathVariable String roomCode) {
        gameService.startGame(roomCode);
        return Map.of("status", "started");
    }
    
    @MessageMapping("/night-action")
    public void nightAction(@Payload NightActionRequest request) {
        gameService.processNightAction(request);
    }
    
    @MessageMapping("/submit-answer")
    public void submitAnswer(@Payload AnswerRequest request) {
        gameService.submitAnswer(request);
    }
    
    @MessageMapping("/start-voting")
    public void startVoting(@Payload Map<String, String> data) {
        gameService.startVotingPhase(data.get("roomCode"));
    }
    
    @MessageMapping("/vote")
    public void vote(@Payload VoteRequest request) {
        gameService.castVote(request);
    }
    
    @MessageMapping("/end-voting")
    public void endVoting(@Payload Map<String, String> data) {
        gameService.endVotingPhase(data.get("roomCode"));
    }
}
