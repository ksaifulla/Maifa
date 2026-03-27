import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { createRoom, joinRoom } from '../services/api'

function Home() {
  const navigate = useNavigate()
  const [username, setUsername] = useState('')
  const [roomCode, setRoomCode] = useState('')
  const [isLoading, setIsLoading] = useState(false)
  const [error, setError] = useState('')

  const handleCreateRoom = async () => {
    if (!username.trim()) {
      setError('Please enter a username')
      return
    }
    setIsLoading(true)
    setError('')
    try {
      const room = await createRoom(username)
      localStorage.setItem('playerId', room.players[0].id)
      navigate(`/lobby/${room.roomCode}`)
    } catch (e) {
      setError('Failed to create room')
    } finally {
      setIsLoading(false)
    }
  }

  const handleJoinRoom = async () => {
    if (!username.trim()) {
      setError('Please enter a username')
      return
    }
    if (!roomCode.trim()) {
      setError('Please enter a room code')
      return
    }
    setIsLoading(true)
    setError('')
    try {
      const room = await joinRoom(roomCode.toUpperCase(), username)
      const player = room.players.find(p => p.username === username)
      if (player) {
        localStorage.setItem('playerId', player.id)
      }
      navigate(`/lobby/${room.roomCode}`)
    } catch (e) {
      setError('Failed to join room. Room may not exist.')
    } finally {
      setIsLoading(false)
    }
  }

  return (
    <div className="min-h-screen flex items-center justify-center p-4">
      <div className="w-full max-w-md">
        <div className="text-center mb-8">
          <h1 className="text-5xl font-bold text-red-600 mb-2">MAFIA</h1>
          <p className="text-gray-400">Social Deception Game</p>
        </div>

        <div className="bg-gray-800 rounded-xl p-6 shadow-2xl">
          <div className="mb-6">
            <label className="block text-sm text-gray-400 mb-2">Your Name</label>
            <input
              type="text"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              placeholder="Enter your name..."
              className="w-full px-4 py-3 bg-gray-700 rounded-lg text-white placeholder-gray-500 focus:outline-none focus:ring-2 focus:ring-red-500"
              maxLength={20}
            />
          </div>

          {error && (
            <div className="mb-4 p-3 bg-red-900/50 border border-red-700 rounded-lg text-red-200 text-sm">
              {error}
            </div>
          )}

          <div className="space-y-4">
            <button
              onClick={handleCreateRoom}
              disabled={isLoading}
              className="w-full py-3 bg-red-600 hover:bg-red-700 disabled:bg-gray-600 rounded-lg font-semibold transition-colors"
            >
              {isLoading ? 'Creating...' : 'Create New Room'}
            </button>

            <div className="flex items-center gap-4 my-4">
              <div className="flex-1 h-px bg-gray-600"></div>
              <span className="text-gray-500 text-sm">or</span>
              <div className="flex-1 h-px bg-gray-600"></div>
            </div>

            <div className="mb-4">
              <label className="block text-sm text-gray-400 mb-2">Room Code</label>
              <input
                type="text"
                value={roomCode}
                onChange={(e) => setRoomCode(e.target.value.toUpperCase())}
                placeholder="Enter 6-digit code..."
                className="w-full px-4 py-3 bg-gray-700 rounded-lg text-white placeholder-gray-500 focus:outline-none focus:ring-2 focus:ring-red-500 text-center text-2xl tracking-widest font-mono"
                maxLength={6}
              />
            </div>

            <button
              onClick={handleJoinRoom}
              disabled={isLoading}
              className="w-full py-3 bg-blue-600 hover:bg-blue-700 disabled:bg-gray-600 rounded-lg font-semibold transition-colors"
            >
              {isLoading ? 'Joining...' : 'Join Room'}
            </button>
          </div>
        </div>

        <div className="mt-6 text-center text-gray-500 text-sm">
          <p>4+ players recommended</p>
          <p className="mt-1">Talk, lie, detect lies, and survive</p>
        </div>
      </div>
    </div>
  )
}

export default Home
