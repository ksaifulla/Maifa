import { Client } from '@stomp/stompjs'

let stompClient = null
const subscribers = new Map()

export function connect(roomCode, onMessage) {
  const socketUrl = `${window.location.protocol === 'https:' ? 'wss:' : 'ws:'}//${window.location.host}/ws`
  
  stompClient = new Client({
    brokerURL: socketUrl,
    reconnectDelay: 5000,
    onConnect: () => {
      stompClient.subscribe(`/topic/room/${roomCode}`, (message) => {
        const data = JSON.parse(message.body)
        onMessage(data)
      })
    }
  })
  
  stompClient.activate()
  return stompClient
}

export function disconnect() {
  if (stompClient) {
    stompClient.deactivate()
    stompClient = null
  }
}

export function send(destination, body) {
  if (stompClient && stompClient.connected) {
    stompClient.publish({ destination, body: JSON.stringify(body) })
  }
}

export function sendNightAction(roomCode, playerId, targetId, actionType) {
  send('/app/night-action', { roomCode, playerId, targetId, actionType })
}

export function sendAnswer(roomCode, playerId, answer) {
  send('/app/submit-answer', { roomCode, playerId, answer })
}

export function startVoting(roomCode) {
  send('/app/start-voting', { roomCode })
}

export function sendVote(roomCode, playerId, targetId) {
  send('/app/vote', { roomCode, playerId, targetId })
}

export function endVoting(roomCode) {
  send('/app/end-voting', { roomCode })
}
