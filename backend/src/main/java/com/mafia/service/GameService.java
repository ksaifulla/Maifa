package com.mafia.service;

import com.mafia.dto.*;
import com.mafia.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GameService {
    
    private final RedisTemplate<String, Object> redisTemplate;
    private final SimpMessagingTemplate messagingTemplate;
    private final QuestionService questionService;
    
    private final Map<String, Room> rooms = new ConcurrentHashMap<>();
    private final Map<String, Long> phaseEndTimes = new ConcurrentHashMap<>();
    private final Map<String, Long> votingEndTimes = new ConcurrentHashMap<>();
    
    private static final String ROOM_PREFIX = "room:";
    
    public Room createRoom(CreateRoomRequest request) {
        String roomCode = generateRoomCode();
        String playerId = UUID.randomUUID().toString();
        
        Player host = Player.builder()
                .id(playerId)
                .username(request.getUsername())
                .sessionId(playerId)
                .alive(true)
                .build();
        
        Room room = Room.builder()
                .roomCode(roomCode)
                .hostId(playerId)
                .players(new ArrayList<>(List.of(host)))
                .dayDurationSeconds(request.getDayDuration() != null ? request.getDayDuration() : 120)
                .nightDurationSeconds(request.getNightDuration() != null ? request.getNightDuration() : 60)
                .votingDurationSeconds(request.getVotingDuration() != null ? request.getVotingDuration() : 45)
                .votes(new ConcurrentHashMap<>())
                .build();
        
        rooms.put(roomCode, room);
        saveRoom(room);
        
        return room;
    }
    
    public Room joinRoom(JoinRoomRequest request) {
        Room room = rooms.get(request.getRoomCode().toUpperCase());
        if (room == null) {
            room = loadRoom(request.getRoomCode().toUpperCase());
        }
        if (room == null) {
            throw new IllegalArgumentException("Room not found");
        }
        
        if (room.getPlayers().size() >= 20) {
            throw new IllegalArgumentException("Room is full");
        }
        
        String playerId = UUID.randomUUID().toString();
        Player newPlayer = Player.builder()
                .id(playerId)
                .username(request.getUsername())
                .sessionId(playerId)
                .alive(true)
                .build();
        
        room.getPlayers().add(newPlayer);
        saveRoom(room);
        
        broadcastToRoom(room.getRoomCode(), "player-joined", newPlayer);
        broadcastPlayerList(room);
        
        return room;
    }
    
    public void startGame(String roomCode) {
        Room room = getRoom(roomCode);
        if (room == null) throw new IllegalArgumentException("Room not found");
        
        int playerCount = room.getPlayers().size();
        if (playerCount < 4) {
            throw new IllegalArgumentException("Need at least 4 players to start");
        }
        
        List<Player> players = new ArrayList<>(room.getPlayers());
        Collections.shuffle(players);
        
        int mafiaCount = calculateMafiaCount(playerCount);
        
        for (int i = 0; i < players.size(); i++) {
            if (i < mafiaCount) {
                players.get(i).setRole(Role.MAFIA);
            } else {
                players.get(i).setRole(Role.TOWN);
            }
        }
        
        if (mafiaCount >= 2) {
            Random rand = new Random();
            int doctorIndex = rand.nextInt(players.size());
            players.get(doctorIndex).setRole(Role.DOCTOR);
        } else {
            for (Player p : players) {
                if (p.getRole() == Role.TOWN) {
                    p.setRole(Role.DOCTOR);
                    break;
                }
            }
        }
        
        Question firstQuestion = questionService.getNextQuestion();
        
        Game game = Game.builder()
                .phase(GamePhase.NIGHT)
                .dayNumber(1)
                .currentQuestion(firstQuestion)
                .alivePlayers(new ArrayList<>(players))
                .playerAnswers(new ConcurrentHashMap<>())
                .votes(new ConcurrentHashMap<>())
                .deathRecord(new ArrayList<>())
                .protectedRecord(new ArrayList<>())
                .build();
        
        room.setGame(game);
        saveRoom(room);
        
        for (Player player : players) {
            String prompt = questionService.getPromptForRole(firstQuestion, player.getRole() == Role.MAFIA);
            Map<String, Object> roleInfo = Map.of(
                    "playerId", player.getId(),
                    "role", player.getRole().name(),
                    "prompt", prompt,
                    "roomCode", roomCode
            );
            messagingTemplate.convertAndSendToUser(player.getSessionId(), "/queue/role", roleInfo);
        }
        
        broadcastToRoom(roomCode, "game-started", Map.of(
                "players", players.stream().map(p -> Map.of("id", p.getId(), "username", p.getUsername())).collect(Collectors.toList()),
                "dayNumber", 1,
                "phase", "NIGHT"
        ));
        
        startNightPhase(room);
    }
    
    private int calculateMafiaCount(int playerCount) {
        if (playerCount < 6) {
            return 1;
        }
        return (int) Math.round(Math.sqrt(playerCount));
    }
    
    private void startNightPhase(Room room) {
        Game game = room.getGame();
        game.setPhase(GamePhase.NIGHT);
        room.getPlayers().forEach(p -> p.setHasActed(false));
        saveRoom(room);
        
        long endTime = System.currentTimeMillis() + (room.getNightDurationSeconds() * 1000L);
        phaseEndTimes.put(room.getRoomCode(), endTime);
        
        broadcastToRoom(room.getRoomCode(), "phase-change", Map.of(
                "phase", "NIGHT",
                "dayNumber", game.getDayNumber(),
                "endTime", endTime
        ));
    }
    
    private void startDayDiscussion(Room room) {
        Game game = room.getGame();
        game.setPhase(GamePhase.DAY_DISCUSSION);
        game.setPlayerAnswers(new ConcurrentHashMap<>());
        game.setVotes(new ConcurrentHashMap<>());
        saveRoom(room);
        
        long endTime = System.currentTimeMillis() + (room.getDayDurationSeconds() * 1000L);
        phaseEndTimes.put(room.getRoomCode(), endTime);
        
        broadcastToRoom(room.getRoomCode(), "phase-change", Map.of(
                "phase", "DAY_DISCUSSION",
                "dayNumber", game.getDayNumber(),
                "endTime", endTime,
                "showAnswers", false
        ));
    }
    
    private void startVoting(Room room) {
        Game game = room.getGame();
        game.setPhase(GamePhase.DAY_VOTING);
        game.setVotes(new ConcurrentHashMap<>());
        saveRoom(room);
        
        long endTime = System.currentTimeMillis() + (room.getVotingDurationSeconds() * 1000L);
        phaseEndTimes.put(room.getRoomCode(), endTime);
        votingEndTimes.put(room.getRoomCode(), endTime);
        
        broadcastToRoom(room.getRoomCode(), "phase-change", Map.of(
                "phase", "DAY_VOTING",
                "dayNumber", game.getDayNumber(),
                "endTime", endTime,
                "showAnswers", true,
                "answers", game.getPlayerAnswers()
        ));
    }
    
    public void processNightAction(NightActionRequest request) {
        Room room = getRoom(request.getRoomCode());
        if (room == null || room.getGame() == null) return;
        
        Player player = room.getPlayers().stream()
                .filter(p -> p.getId().equals(request.getPlayerId()))
                .findFirst().orElse(null);
        
        if (player == null || !player.isAlive()) return;
        if (room.getGame().getPhase() != GamePhase.NIGHT) return;
        
        if (player.getRole() == Role.MAFIA) {
            room.getGame().setMafiaKillTarget(request.getTargetId());
            player.setHasActed(true);
        } else if (player.getRole() == Role.DOCTOR) {
            if (request.getTargetId() != null && !request.getTargetId().equals(player.getId())) {
                Player target = room.getPlayers().stream()
                        .filter(p -> p.getId().equals(request.getTargetId()))
                        .findFirst().orElse(null);
                
                if (target != null && target.getLastProtectedPlayerId() == null) {
                    room.getGame().setDoctorProtectTarget(request.getTargetId());
                    player.setHasActed(true);
                }
            } else if (request.getTargetId() == null || request.getTargetId().equals(player.getId())) {
                if (player.getLastProtectedPlayerId() == null) {
                    room.getGame().setDoctorProtectTarget(player.getId());
                    player.setHasActed(true);
                }
            }
        }
        
        saveRoom(room);
        
        broadcastToRoom(room.getRoomCode(), "action-received", Map.of(
                "playerId", player.getId(),
                "role", player.getRole().name()
        ));
        
        boolean allActed = room.getPlayers().stream()
                .filter(p -> p.isAlive() && (p.getRole() == Role.MAFIA || p.getRole() == Role.DOCTOR))
                .allMatch(Player::isHasActed);
        
        if (allActed) {
            endNightPhase(room.getRoomCode());
        }
    }
    
    private void endNightPhase(String roomCode) {
        Room room = getRoom(roomCode);
        if (room == null) return;
        
        Game game = room.getGame();
        String killTarget = game.getMafiaKillTarget();
        String protectTarget = game.getDoctorProtectTarget();
        
        List<String> deaths = new ArrayList<>();
        List<String> saves = new ArrayList<>();
        
        if (killTarget != null && !killTarget.equals(protectTarget)) {
            Player target = room.getPlayers().stream()
                    .filter(p -> p.getId().equals(killTarget))
                    .findFirst().orElse(null);
            
            if (target != null) {
                target.setAlive(false);
                deaths.add(target.getUsername() + " was eliminated by the Mafia!");
            }
        }
        
        if (protectTarget != null) {
            Player doctor = room.getPlayers().stream()
                    .filter(p -> p.getRole() == Role.DOCTOR)
                    .findFirst().orElse(null);
            
            if (doctor != null) {
                doctor.setLastProtectedPlayerId(protectTarget);
                Player protectedPlayer = room.getPlayers().stream()
                        .filter(p -> p.getId().equals(protectTarget))
                        .findFirst().orElse(null);
                if (protectedPlayer != null) {
                    saves.add(protectedPlayer.getUsername() + " was saved by the Doctor!");
                }
            }
        }
        
        game.setDeathRecord(deaths);
        game.setProtectedRecord(saves);
        
        game.setAlivePlayers(room.getPlayers().stream()
                .filter(Player::isAlive)
                .collect(Collectors.toList()));
        
        if (checkWinCondition(room)) {
            return;
        }
        
        startDayDiscussion(room);
    }
    
    public void submitAnswer(AnswerRequest request) {
        Room room = getRoom(request.getRoomCode());
        if (room == null || room.getGame() == null) return;
        
        Game game = room.getGame();
        if (game.getPhase() != GamePhase.DAY_DISCUSSION) return;
        
        Player player = room.getPlayers().stream()
                .filter(p -> p.getId().equals(request.getPlayerId()))
                .findFirst().orElse(null);
        
        if (player == null || !player.isAlive()) return;
        
        game.getPlayerAnswers().put(player.getId(), request.getAnswer());
        player.setAnswer(request.getAnswer());
        saveRoom(room);
        
        broadcastToRoom(room.getRoomCode(), "answer-submitted", Map.of(
                "playerId", player.getId(),
                "username", player.getUsername()
        ));
    }
    
    public void startVotingPhase(String roomCode) {
        Room room = getRoom(roomCode);
        if (room == null || room.getGame() == null) return;
        
        if (room.getGame().getPhase() != GamePhase.DAY_DISCUSSION) return;
        
        startVoting(room);
    }
    
    public void castVote(VoteRequest request) {
        Room room = getRoom(request.getRoomCode());
        if (room == null || room.getGame() == null) return;
        
        Game game = room.getGame();
        if (game.getPhase() != GamePhase.DAY_VOTING) return;
        
        Player player = room.getPlayers().stream()
                .filter(p -> p.getId().equals(request.getPlayerId()))
                .findFirst().orElse(null);
        
        if (player == null || !player.isAlive()) return;
        
        if (game.getVotes().containsKey(request.getPlayerId())) return;
        
        game.getVotes().put(request.getPlayerId(), request.getTargetId());
        saveRoom(room);
        
        broadcastToRoom(room.getRoomCode(), "vote-cast", Map.of(
                "playerId", player.getId(),
                "username", player.getUsername(),
                "targetId", request.getTargetId()
        ));
    }
    
    public void endVotingPhase(String roomCode) {
        Room room = getRoom(roomCode);
        if (room == null) return;
        
        Game game = room.getGame();
        if (game.getPhase() != GamePhase.DAY_VOTING) return;
        
        Map<String, Integer> voteCounts = new HashMap<>();
        List<Player> aliveVoters = game.getAlivePlayers();
        
        for (String voterId : game.getVotes().keySet()) {
            String targetId = game.getVotes().get(voterId);
            voteCounts.merge(targetId, 1, Integer::sum);
        }
        
        String mostVoted = null;
        int maxVotes = 0;
        boolean tie = false;
        
        for (Map.Entry<String, Integer> entry : voteCounts.entrySet()) {
            if (entry.getValue() > maxVotes) {
                maxVotes = entry.getValue();
                mostVoted = entry.getKey();
                tie = false;
            } else if (entry.getValue() == maxVotes) {
                tie = true;
            }
        }
        
        final String finalMostVoted = mostVoted;
        final boolean finalTie = tie;
        List<String> deaths = new ArrayList<>();
        
        if (!finalTie && finalMostVoted != null) {
            Player eliminated = room.getPlayers().stream()
                    .filter(p -> p.getId().equals(finalMostVoted))
                    .findFirst().orElse(null);
            
            if (eliminated != null) {
                eliminated.setAlive(false);
                deaths.add(eliminated.getUsername() + " was voted out! Role: " + eliminated.getRole());
            }
        } else {
            deaths.add("Vote tied! No one was eliminated.");
        }
        
        game.setDeathRecord(deaths);
        game.setAlivePlayers(room.getPlayers().stream()
                .filter(Player::isAlive)
                .collect(Collectors.toList()));
        
        broadcastToRoom(roomCode, "voting-result", Map.of(
                "deaths", deaths,
                "votes", voteCounts
        ));
        
        saveRoom(room);
        
        if (checkWinCondition(room)) {
            return;
        }
        
        game.setPhase(GamePhase.NIGHT);
        game.setDayNumber(game.getDayNumber() + 1);
        game.setMafiaKillTarget(null);
        game.setDoctorProtectTarget(null);
        game.setCurrentQuestion(questionService.getNextQuestion());
        
        room.getPlayers().forEach(p -> p.setHasActed(false));
        
        saveRoom(room);
        
        broadcastToRoom(roomCode, "phase-change", Map.of(
                "phase", "NIGHT",
                "dayNumber", game.getDayNumber(),
                "deaths", deaths
        ));
        
        startNightPhase(room);
    }
    
    private boolean checkWinCondition(Room room) {
        Game game = room.getGame();
        
        long aliveMafia = game.getAlivePlayers().stream()
                .filter(p -> p.getRole() == Role.MAFIA)
                .count();
        
        long aliveTown = game.getAlivePlayers().stream()
                .filter(p -> p.getRole() != Role.MAFIA)
                .count();
        
        if (aliveMafia == 0) {
            game.setPhase(GamePhase.GAME_OVER);
            game.setWinner("TOWN");
            saveRoom(room);
            broadcastToRoom(room.getRoomCode(), "game-over", Map.of(
                    "winner", "TOWN",
                    "allRoles", room.getPlayers().stream()
                            .map(p -> Map.of("username", p.getUsername(), "role", p.getRole().name(), "alive", p.isAlive()))
                            .collect(Collectors.toList())
            ));
            return true;
        }
        
        if (aliveMafia >= aliveTown) {
            game.setPhase(GamePhase.GAME_OVER);
            game.setWinner("MAFIA");
            saveRoom(room);
            broadcastToRoom(room.getRoomCode(), "game-over", Map.of(
                    "winner", "MAFIA",
                    "allRoles", room.getPlayers().stream()
                            .map(p -> Map.of("username", p.getUsername(), "role", p.getRole().name(), "alive", p.isAlive()))
                            .collect(Collectors.toList())
            ));
            return true;
        }
        
        return false;
    }
    
    @Scheduled(fixedRate = 1000)
    public void checkPhaseTimers() {
        long now = System.currentTimeMillis();
        
        for (Map.Entry<String, Long> entry : phaseEndTimes.entrySet()) {
            String roomCode = entry.getKey();
            Long endTime = entry.getValue();
            
            if (endTime != null && now >= endTime) {
                phaseEndTimes.remove(roomCode);
                Room room = getRoom(roomCode);
                if (room != null && room.getGame() != null) {
                    GamePhase phase = room.getGame().getPhase();
                    
                    if (phase == GamePhase.NIGHT) {
                        endNightPhase(roomCode);
                    } else if (phase == GamePhase.DAY_DISCUSSION) {
                        startVoting(room);
                    }
                }
            }
        }
        
        for (Map.Entry<String, Long> entry : votingEndTimes.entrySet()) {
            String roomCode = entry.getKey();
            Long endTime = entry.getValue();
            
            if (endTime != null && now >= endTime) {
                votingEndTimes.remove(roomCode);
                Room room = getRoom(roomCode);
                if (room != null && room.getGame() != null) {
                    if (room.getGame().getPhase() == GamePhase.DAY_VOTING) {
                        endVotingPhase(roomCode);
                    }
                }
            }
        }
    }
    
    public Room getRoom(String roomCode) {
        Room room = rooms.get(roomCode);
        if (room == null) {
            room = loadRoom(roomCode);
        }
        return room;
    }
    
    public Map<String, Object> getPlayerState(String roomCode, String playerId) {
        Room room = getRoom(roomCode);
        if (room == null) throw new IllegalArgumentException("Room not found");
        
        Player player = room.getPlayers().stream()
                .filter(p -> p.getId().equals(playerId))
                .findFirst().orElse(null);
        
        if (player == null) throw new IllegalArgumentException("Player not found");
        
        Map<String, Object> state = new HashMap<>();
        state.put("playerId", player.getId());
        state.put("username", player.getUsername());
        state.put("isHost", room.getHostId().equals(playerId));
        state.put("isAlive", player.isAlive());
        
        if (room.getGame() != null) {
            Game game = room.getGame();
            state.put("phase", game.getPhase().name());
            state.put("dayNumber", game.getDayNumber());
            state.put("alivePlayers", game.getAlivePlayers().stream()
                    .map(p -> Map.of("id", p.getId(), "username", p.getUsername(), "alive", p.isAlive()))
                    .collect(Collectors.toList()));
            
            if (player.isAlive()) {
                state.put("role", player.getRole() != null ? player.getRole().name() : null);
                
                if (game.getCurrentQuestion() != null) {
                    String prompt = questionService.getPromptForRole(game.getCurrentQuestion(), player.getRole() == Role.MAFIA);
                    state.put("currentPrompt", prompt);
                }
                
                if (player.getRole() == Role.MAFIA) {
                    state.put("fellowMafia", room.getPlayers().stream()
                            .filter(p -> p.getRole() == Role.MAFIA && !p.getId().equals(playerId))
                            .map(p -> Map.of("id", p.getId(), "username", p.getUsername()))
                            .collect(Collectors.toList()));
                }
                
                if (game.getPhase() == GamePhase.DAY_DISCUSSION) {
                    state.put("showAnswers", false);
                    if (!game.getPlayerAnswers().containsKey(playerId)) {
                        state.put("needsAnswer", true);
                    }
                }
                
                if (game.getPhase() == GamePhase.DAY_VOTING) {
                    state.put("showAnswers", true);
                    state.put("answers", game.getPlayerAnswers());
                    state.put("votes", game.getVotes());
                }
            } else {
                state.put("role", player.getRole() != null ? player.getRole().name() : null);
                state.put("showAnswers", true);
                state.put("answers", game.getPlayerAnswers());
                state.put("allRoles", room.getPlayers().stream()
                        .map(p -> Map.of("username", p.getUsername(), "role", p.getRole().name()))
                        .collect(Collectors.toList()));
            }
            
            Long endTime = phaseEndTimes.get(roomCode);
            if (endTime != null) {
                state.put("endTime", endTime);
            }
        }
        
        return state;
    }
    
    public Room getFullGameState(String roomCode) {
        Room room = getRoom(roomCode);
        if (room == null) return null;
        
        Room state = Room.builder()
                .roomCode(room.getRoomCode())
                .hostId(room.getHostId())
                .players(room.getPlayers().stream()
                        .map(p -> Player.builder()
                                .id(p.getId())
                                .username(p.getUsername())
                                .alive(p.isAlive())
                                .role(p.getRole())
                                .answer(p.getAnswer())
                                .build())
                        .collect(Collectors.toList()))
                .dayDurationSeconds(room.getDayDurationSeconds())
                .nightDurationSeconds(room.getNightDurationSeconds())
                .votingDurationSeconds(room.getVotingDurationSeconds())
                .build();
        
        if (room.getGame() != null) {
            state.setGame(Game.builder()
                    .phase(room.getGame().getPhase())
                    .dayNumber(room.getGame().getDayNumber())
                    .currentQuestion(room.getGame().getCurrentQuestion())
                    .alivePlayers(room.getGame().getAlivePlayers())
                    .playerAnswers(room.getGame().getPlayerAnswers())
                    .deathRecord(room.getGame().getDeathRecord())
                    .protectedRecord(room.getGame().getProtectedRecord())
                    .winner(room.getGame().getWinner())
                    .build());
        }
        
        return state;
    }
    
    private String generateRoomCode() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        StringBuilder code = new StringBuilder();
        Random rand = new Random();
        for (int i = 0; i < 6; i++) {
            code.append(chars.charAt(rand.nextInt(chars.length())));
        }
        return code.toString();
    }
    
    private void saveRoom(Room room) {
        redisTemplate.opsForValue().set(ROOM_PREFIX + room.getRoomCode(), room, 2, TimeUnit.HOURS);
        rooms.put(room.getRoomCode(), room);
    }
    
    private Room loadRoom(String roomCode) {
        Object obj = redisTemplate.opsForValue().get(ROOM_PREFIX + roomCode);
        if (obj instanceof Room) {
            Room room = (Room) obj;
            rooms.put(roomCode, room);
            return room;
        }
        return null;
    }
    
    private void broadcastToRoom(String roomCode, String event, Object data) {
        messagingTemplate.convertAndSend("/topic/room/" + roomCode, Message.builder()
                .type(event)
                .payload(data)
                .build());
    }
    
    private void broadcastPlayerList(Room room) {
        List<Map<String, String>> players = room.getPlayers().stream()
                .map(p -> {
                    Map<String, String> map = new java.util.HashMap<>();
                    map.put("id", p.getId());
                    map.put("username", p.getUsername());
                    return map;
                })
                .collect(Collectors.toList());
        broadcastToRoom(room.getRoomCode(), "player-list", players);
    }
}
