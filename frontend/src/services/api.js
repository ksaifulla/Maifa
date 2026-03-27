const API_BASE = '/api'

export async function createRoom(username, settings = {}) {
  const response = await fetch(`${API_BASE}/rooms`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, ...settings })
  })
  return response.json()
}

export async function joinRoom(roomCode, username) {
  const response = await fetch(`${API_BASE}/rooms/join`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ roomCode, username })
  })
  return response.json()
}

export async function getRoom(roomCode) {
  const response = await fetch(`${API_BASE}/rooms/${roomCode}`)
  return response.json()
}

export async function getPlayerState(roomCode, playerId) {
  const response = await fetch(`${API_BASE}/rooms/${roomCode}/state/${playerId}`)
  return response.json()
}

export async function startGame(roomCode) {
  const response = await fetch(`${API_BASE}/rooms/${roomCode}/start`, {
    method: 'POST'
  })
  return response.json()
}
