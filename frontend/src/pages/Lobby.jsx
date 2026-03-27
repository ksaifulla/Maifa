import { useState, useEffect } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { getRoom, startGame } from '../services/api'
import { connect, disconnect } from '../services/websocket'

function Lobby() {
  const { roomCode } = useParams()
  const navigate = useNavigate()
  const [room, setRoom] = useState(null)
  const [players, setPlayers] = useState([])
  const [isHost, setIsHost] = useState(false)
  const [isStarting, setIsStarting] = useState(false)
  const [error, setError] = useState('')
  const playerId = localStorage.getItem('playerId')

  useEffect(() => {
    loadRoom()
    
    const client = connect(roomCode, (message) => {
      switch (message.type) {
        case 'player-joined':
          setPlayers(prev => [...prev, message.payload])
          break
        case 'player-list':
          setPlayers(message.payload)
          break
        case 'game-started':
          navigate(`/game/${roomCode}`)
          break
      }
    })

    return () => disconnect()
  }, [roomCode])

  const loadRoom = async () => {
    try {
      const data = await getRoom(roomCode)
      setRoom(data)
      setPlayers(data.players)
      setIsHost(data.hostId === playerId)
    } catch (e) {
      setError('Failed to load room')
    }
  }

  const handleStart = async () => {
    if (players.length < 4) {
      setError('Need at least 4 players to start')
      return
    }
    setIsStarting(true)
    setError('')
    try {
      await startGame(roomCode)
    } catch (e) {
      setError('Failed to start game')
      setIsStarting(false)
    }
  }

  const copyRoomCode = () => {
    navigator.clipboard.writeText(roomCode)
  }

  if (!room) {
    return (
      <div className="min-h-screen flex items-center justify-center">
        <div className="animate-spin w-8 h-8 border-4 border-red-600 border-t-transparent rounded-full"></div>
      </div>
    )
  }

  return (
    <div className="min-h-screen p-4">
      <div className="max-w-2xl mx-auto">
        <div className="text-center mb-8">
          <h2 className="text-3xl font-bold mb-2">Game Lobby</h2>
          <div className="flex items-center justify-center gap-3">
            <span className="text-gray-400">Room Code:</span>
            <button 
              onClick={copyRoomCode}
              className="px-4 py-2 bg-gray-800 rounded-lg font-mono text-2xl tracking-widest text-red-500 hover:bg-gray-700 transition-colors"
            >
              {roomCode}
            </button>
            <span className="text-gray-500 text-sm">Click to copy</span>
          </div>
        </div>

        {error && (
          <div className="mb-4 p-3 bg-red-900/50 border border-red-700 rounded-lg text-red-200 text-sm">
            {error}
          </div>
        )}

        <div className="bg-gray-800 rounded-xl p-6 mb-6">
          <h3 className="text-lg font-semibold mb-4">Players ({players.length})</h3>
          <div className="grid grid-cols-2 gap-3">
            {players.map((player) => (
              <div 
                key={player.id} 
                className={`p-3 rounded-lg flex items-center gap-3 ${
                  player.id === playerId ? 'bg-red-900/30 border border-red-700' : 'bg-gray-700'
                }`}
              >
                <div className="w-10 h-10 rounded-full bg-gray-600 flex items-center justify-center text-lg font-bold">
                  {player.username.charAt(0).toUpperCase()}
                </div>
                <div className="flex-1">
                  <div className="font-medium">
                    {player.username}
                    {player.id === playerId && <span className="ml-2 text-xs text-red-400">(You)</span>}
                  </div>
                  {player.id === room.hostId && (
                    <div className="text-xs text-yellow-400">Host</div>
                  )}
                </div>
              </div>
            ))}
          </div>
        </div>

        <div className="bg-gray-800 rounded-xl p-6 mb-6">
          <h3 className="text-lg font-semibold mb-4">Game Settings</h3>
          <div className="grid grid-cols-3 gap-4 text-center">
            <div className="bg-gray-700 p-3 rounded-lg">
              <div className="text-2xl font-bold text-blue-400">{room.dayDurationSeconds}s</div>
              <div className="text-sm text-gray-400">Day Phase</div>
            </div>
            <div className="bg-gray-700 p-3 rounded-lg">
              <div className="text-2xl font-bold text-indigo-400">{room.nightDurationSeconds}s</div>
              <div className="text-sm text-gray-400">Night Phase</div>
            </div>
            <div className="bg-gray-700 p-3 rounded-lg">
              <div className="text-2xl font-bold text-purple-400">{room.votingDurationSeconds}s</div>
              <div className="text-sm text-gray-400">Voting Phase</div>
            </div>
          </div>
        </div>

        {isHost && (
          <button
            onClick={handleStart}
            disabled={isStarting || players.length < 4}
            className={`w-full py-4 rounded-xl font-bold text-lg transition-all ${
              players.length >= 4
                ? 'bg-red-600 hover:bg-red-700 mafia-pulse'
                : 'bg-gray-600 cursor-not-allowed'
            }`}
          >
            {isStarting ? 'Starting...' : players.length < 4 
              ? `Need ${4 - players.length} more player(s)` 
              : 'Start Game'}
          </button>
        )}

        {!isHost && (
          <div className="text-center text-gray-400 py-4">
            Waiting for host to start the game...
          </div>
        )}
      </div>
    </div>
  )
}

export default Lobby
