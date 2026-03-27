# Mafia - Social Deception Game

A real-time multiplayer social deduction game where players are secretly split into Mafia and Town factions.

## Features

- Real-time gameplay with WebSocket communication
- Role-based gameplay: Mafia, Town, and Doctor
- Sophisticated prompt system with blended questions
- Host-controlled game settings (timers, etc.)
- Guest play without login required

## Quick Start

```bash
# Start all services
docker-compose up

# Or for development
cd backend && mvn spring-boot:run
cd frontend && npm run dev
```

## Game Rules

### Roles
- **Mafia**: Knows other Mafia members, secretly eliminates players at night
- **Doctor**: Can protect one player each night (cannot protect same player twice)
- **Town**: Regular players who must identify and vote out the Mafia

### Phases
1. **Night**: Mafia chooses victim, Doctor protects
2. **Day Discussion**: Players answer prompts and discuss
3. **Voting**: Players vote to eliminate a suspect

### Win Conditions
- **Town wins**: All Mafia eliminated
- **Mafia wins**: Mafia equals or exceeds Town in numbers

## Tech Stack

- **Backend**: Spring Boot 3.x, WebSockets (STOMP), Redis
- **Frontend**: React 18+, TailwindCSS, STOMP.js
- **Infrastructure**: Docker, Docker Compose
