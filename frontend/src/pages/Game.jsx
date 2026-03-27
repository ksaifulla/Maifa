import { useState, useEffect, useCallback, useRef } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { getPlayerState } from '../services/api'
import { connect, disconnect, sendNightAction, sendAnswer, startVoting, sendVote } from '../services/websocket'
import { Role } from '../types'

function Game() {
  const { roomCode } = useParams()
  const navigate = useNavigate()
  const playerId = localStorage.getItem('playerId')
  
  const [state, setState] = useState(null)
  const [role, setRole] = useState(null)
  const [isAlive, setIsAlive] = useState(true)
  const [prompt, setPrompt] = useState('')
  const [answer, setAnswer] = useState('')
  const [selectedTarget, setSelectedTarget] = useState(null)
  const [timeLeft, setTimeLeft] = useState(0)
  const [endTime, setEndTime] = useState(null)
  const [fellowMafia, setFellowMafia] = useState([])
  const [showAnswers, setShowAnswers] = useState(false)
  const [needsAnswer, setNeedsAnswer] = useState(false)
  const [allRoles, setAllRoles] = useState([])
  
  const pollRef = useRef(null)
  const timerRef = useRef(null)

  useEffect(() => {
    loadState()
    const client = connect(roomCode, handleMessage)
    
    pollRef.current = setInterval(loadState, 1500)
    
    return () => {
      disconnect()
      if (pollRef.current) clearInterval(pollRef.current)
      if (timerRef.current) clearInterval(timerRef.current)
    }
  }, [roomCode])

  useEffect(() => {
    if (timerRef.current) {
      clearInterval(timerRef.current)
      timerRef.current = null
    }
    
    if (endTime && endTime > Date.now()) {
      timerRef.current = setInterval(() => {
        const remaining = Math.ceil((endTime - Date.now()) / 1000)
        setTimeLeft(Math.max(0, remaining))
        if (remaining <= 0 && timerRef.current) {
          clearInterval(timerRef.current)
          timerRef.current = null
        }
      }, 1000)
    }
    
    return () => {
      if (timerRef.current) {
        clearInterval(timerRef.current)
        timerRef.current = null
      }
    }
  }, [endTime])

  const loadState = async () => {
    try {
      const data = await getPlayerState(roomCode, playerId)
      setState(data)
      
      if (data.role !== undefined && data.role !== null) {
        setRole(data.role)
      }
      setIsAlive(data.isAlive ?? true)
      setPrompt(data.currentPrompt || '')
      setFellowMafia(data.fellowMafia || [])
      setShowAnswers(data.showAnswers || false)
      setNeedsAnswer(data.needsAnswer || false)
      setAllRoles(data.allRoles || [])
      
      if (data.endTime) {
        setEndTime(data.endTime)
      }
      
      if (data.phase === 'GAME_OVER') {
        if (pollRef.current) clearInterval(pollRef.current)
      }
    } catch (e) {
      console.error('Failed to load state', e)
    }
  }

  const handleMessage = useCallback((message) => {
    if (message.type === 'phase-change') {
      if (message.payload.endTime) {
        setEndTime(message.payload.endTime)
      }
      loadState()
      if (message.payload.showAnswers !== undefined) {
        setShowAnswers(message.payload.showAnswers)
      }
    } else if (message.type === 'answer-submitted' || 
               message.type === 'vote-cast' || 
               message.type === 'voting-result' ||
               message.type === 'game-over' ||
               message.type === 'action-received') {
      loadState()
    }
  }, [])

  const handleNightAction = (targetId) => {
    setSelectedTarget(targetId)
    sendNightAction(roomCode, playerId, targetId, role === Role.MAFIA ? 'KILL' : 'PROTECT')
  }

  const handleSubmitAnswer = () => {
    if (answer.trim()) {
      sendAnswer(roomCode, playerId, answer.trim())
      setAnswer('')
      setNeedsAnswer(false)
    }
  }

  const handleVote = (targetId) => {
    sendVote(roomCode, playerId, targetId)
  }

  const handleStartVoting = () => {
    startVoting(roomCode)
  }

  const getRoleColor = (r) => {
    switch (r) {
      case Role.MAFIA: return 'bg-red-600 text-white'
      case Role.DOCTOR: return 'bg-green-600 text-white'
      default: return 'bg-blue-600 text-white'
    }
  }

  const getRoleTextColor = (r) => {
    switch (r) {
      case Role.MAFIA: return 'text-red-400'
      case Role.DOCTOR: return 'text-green-400'
      default: return 'text-blue-400'
    }
  }

  const formatTime = (seconds) => {
    const mins = Math.floor(seconds / 60)
    const secs = seconds % 60
    return `${mins}:${secs.toString().padStart(2, '0')}`
  }

  const getPhaseColor = (phase) => {
    switch (phase) {
      case 'NIGHT': return 'from-indigo-950 to-gray-900'
      case 'DAY_VOTING': return 'from-purple-950 to-gray-900'
      default: return 'from-amber-950 to-gray-900'
    }
  }

  const getPhaseText = (phase) => {
    switch (phase) {
      case 'NIGHT': return 'NIGHT'
      case 'DAY_VOTING': return 'VOTING'
      default: return 'DISCUSSION'
    }
  }

  if (!state) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-gradient-to-br from-gray-900 to-gray-800">
        <div className="animate-spin w-12 h-12 border-4 border-red-600 border-t-transparent rounded-full"></div>
      </div>
    )
  }

  const currentPhase = state.phase || 'WAITING'

  if (currentPhase === 'GAME_OVER') {
    return (
      <div className="min-h-screen bg-gradient-to-br from-gray-900 to-gray-800 flex items-center justify-center p-4">
        <div className="text-center max-w-2xl mx-auto fade-in">
          <div className={`text-6xl font-bold mb-4 ${state.winner === 'MAFIA' ? 'text-red-500' : 'text-blue-500'}`}>
            {state.winner} WINS!
          </div>
          <p className="text-gray-400 mb-8">
            Your role: <span className={getRoleTextColor(role)}>{role}</span>
          </p>
          
          <div className="bg-gray-800/80 backdrop-blur rounded-2xl p-6 mb-8 border border-gray-700">
            <h3 className="text-lg font-semibold mb-4 text-gray-300">All Roles Revealed</h3>
            <div className="grid grid-cols-2 md:grid-cols-3 gap-3">
              {allRoles.map((p, i) => (
                <div key={i} className={`p-4 rounded-xl ${p.alive ? 'bg-gray-700/50' : 'bg-gray-900/50 opacity-60'}`}>
                  <p className="font-semibold text-white">{p.username}</p>
                  <p className={`text-sm font-medium ${getRoleTextColor(p.role)}`}>{p.role}</p>
                  {!p.alive && <span className="text-xs text-red-400 mt-1 block">Eliminated</span>}
                </div>
              ))}
            </div>
          </div>
          
          <button
            onClick={() => navigate('/')}
            className="px-8 py-3 bg-gradient-to-r from-red-600 to-red-700 hover:from-red-700 hover:to-red-800 rounded-xl font-semibold text-white shadow-lg transition-all"
          >
            Play Again
          </button>
        </div>
      </div>
    )
  }

  const alivePlayers = state.alivePlayers || []
  const aliveCount = alivePlayers.filter(p => p.alive).length

  return (
    <div className={`min-h-screen bg-gradient-to-br ${getPhaseColor(currentPhase)} p-4`}>
      <div className="max-w-6xl mx-auto">
        <div className="flex items-center justify-between mb-6">
          <div>
            <span className="text-gray-400 text-sm">Day {state.dayNumber}</span>
            <h1 className={`text-3xl font-bold ${
              currentPhase === 'NIGHT' ? 'text-indigo-400' : 
              currentPhase === 'DAY_VOTING' ? 'text-purple-400' : 'text-amber-400'
            }`}>
              {getPhaseText(currentPhase)}
            </h1>
          </div>
          <div className={`text-4xl font-mono font-bold px-6 py-3 rounded-2xl ${
            timeLeft <= 10 && timeLeft > 0 ? 'bg-red-600 text-white animate-pulse' : 'bg-gray-800/80 text-white'
          }`}>
            {formatTime(timeLeft)}
          </div>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <div className="lg:col-span-2 space-y-4">
            {isAlive && (
              <div className="bg-gray-800/80 backdrop-blur rounded-2xl p-6 border border-gray-700">
                <div className="flex items-center gap-4">
                  <div className="w-20 h-20 rounded-2xl bg-gradient-to-br from-blue-600 to-purple-600 flex items-center justify-center text-3xl font-bold text-white shadow-lg">
                    {state.username?.charAt(0).toUpperCase()}
                  </div>
                  <div className="flex-1">
                    <p className="text-2xl font-bold text-white">{state.username}</p>
                    {role && (
                      <p className={`text-lg font-bold ${getRoleTextColor(role)}`}>
                        {role === Role.MAFIA ? 'YOU ARE MAFIA!' : 
                         role === Role.DOCTOR ? 'YOU ARE THE DOCTOR!' : 
                         'YOU ARE A TOWNIE'}
                      </p>
                    )}
                  </div>
                </div>
                
                {fellowMafia.length > 0 && (
                  <div className="mt-4 p-4 bg-red-900/30 rounded-xl border border-red-700/50">
                    <p className="text-sm text-red-400 font-semibold mb-2">Fellow Mafia:</p>
                    <div className="flex flex-wrap gap-2">
                      {fellowMafia.map(m => (
                        <span key={m.id} className="px-3 py-1 bg-red-800/50 rounded-lg text-sm text-red-200">
                          {m.username}
                        </span>
                      ))}
                    </div>
                  </div>
                )}
              </div>
            )}

            {!isAlive && (
              <div className="bg-yellow-900/30 backdrop-blur rounded-2xl p-6 border-2 border-yellow-600/50">
                <div className="text-center">
                  <div className="text-5xl mb-2">💀</div>
                  <h2 className="text-2xl font-bold text-yellow-500 mb-2">You Have Been Eliminated!</h2>
                  <p className="text-gray-400">Your role was: <span className={`font-bold ${getRoleTextColor(role)}`}>{role}</span></p>
                </div>
              </div>
            )}

            {isAlive && currentPhase === 'NIGHT' && role === Role.MAFIA && (
              <div className="bg-gray-800/80 backdrop-blur rounded-2xl p-6 border border-red-700/50">
                <h2 className="text-xl font-bold text-red-400 mb-4 flex items-center gap-2">
                  <span className="w-3 h-3 bg-red-500 rounded-full animate-pulse"></span>
                  Choose a victim to eliminate
                </h2>
                <div className="grid grid-cols-2 md:grid-cols-3 gap-3">
                  {alivePlayers.filter(p => p.id !== playerId && p.alive).map(player => (
                    <button
                      key={player.id}
                      onClick={() => handleNightAction(player.id)}
                      className={`p-4 rounded-xl text-left transition-all font-medium ${
                        selectedTarget === player.id 
                          ? 'bg-red-600 text-white ring-2 ring-red-400 scale-105' 
                          : 'bg-gray-700 hover:bg-gray-600 text-white'
                      }`}
                    >
                      {player.username}
                    </button>
                  ))}
                </div>
              </div>
            )}

            {isAlive && currentPhase === 'NIGHT' && role === Role.DOCTOR && (
              <div className="bg-gray-800/80 backdrop-blur rounded-2xl p-6 border border-green-700/50">
                <h2 className="text-xl font-bold text-green-400 mb-4 flex items-center gap-2">
                  <span>🛡️</span> Choose someone to protect
                </h2>
                <div className="grid grid-cols-2 md:grid-cols-3 gap-3">
                  {alivePlayers.filter(p => p.alive).map(player => (
                    <button
                      key={player.id}
                      onClick={() => handleNightAction(player.id)}
                      className={`p-4 rounded-xl text-left transition-all font-medium ${
                        selectedTarget === player.id 
                          ? 'bg-green-600 text-white ring-2 ring-green-400 scale-105' 
                          : 'bg-gray-700 hover:bg-gray-600 text-white'
                      }`}
                    >
                      {player.username} {player.id === playerId && '(You)'}
                    </button>
                  ))}
                </div>
              </div>
            )}

            {isAlive && currentPhase === 'NIGHT' && role === Role.TOWN && (
              <div className="bg-gray-800/80 backdrop-blur rounded-2xl p-6 border border-gray-700">
                <h2 className="text-xl font-bold text-blue-400 mb-4">🌙 Night Phase</h2>
                <p className="text-gray-400">Wait while the Mafia and Doctor make their moves...</p>
              </div>
            )}

            {(currentPhase === 'DAY_DISCUSSION' || currentPhase === 'DAY_VOTING') && (
              <div className="bg-gray-800/80 backdrop-blur rounded-2xl p-6 border border-gray-700 space-y-4">
                <div>
                  <h2 className="text-lg font-semibold text-gray-400 mb-2">Discussion Question</h2>
                  <div className="p-4 bg-gradient-to-r from-blue-900/50 to-purple-900/50 rounded-xl text-xl font-medium text-white border border-blue-500/30">
                    {prompt}
                  </div>
                </div>

                {isAlive && !showAnswers && (
                  <div>
                    <label className="block text-sm text-gray-400 mb-2">Your Answer</label>
                    <div className="flex gap-3">
                      <input
                        type="text"
                        value={answer}
                        onChange={(e) => setAnswer(e.target.value)}
                        placeholder="Type your answer..."
                        className="flex-1 px-4 py-3 bg-gray-700 rounded-xl text-white placeholder-gray-500 focus:outline-none focus:ring-2 focus:ring-blue-500"
                        maxLength={150}
                        disabled={!needsAnswer}
                      />
                      {needsAnswer && (
                        <button
                          onClick={handleSubmitAnswer}
                          disabled={!answer.trim()}
                          className="px-6 py-3 bg-gradient-to-r from-blue-600 to-blue-700 hover:from-blue-700 hover:to-blue-800 disabled:from-gray-600 disabled:to-gray-700 rounded-xl font-semibold text-white transition-all"
                        >
                          Submit
                        </button>
                      )}
                    </div>
                  </div>
                )}

                {(showAnswers || !isAlive) && state.answers && Object.keys(state.answers).length > 0 && (
                  <div>
                    <h3 className="text-sm font-semibold text-gray-400 mb-3">All Answers:</h3>
                    <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                      {Object.entries(state.answers).map(([pid, ans]) => {
                        const player = alivePlayers.find(p => p.id === pid) || { username: 'Unknown', alive: true }
                        return (
                          <div key={pid} className="p-4 bg-gray-700/50 rounded-xl border border-gray-600">
                            <p className="font-semibold text-blue-400">{player.username}</p>
                            <p className="text-gray-300 italic">"{ans}"</p>
                          </div>
                        )
                      })}
                    </div>
                  </div>
                )}

                {currentPhase === 'DAY_DISCUSSION' && (
                  <button
                    onClick={handleStartVoting}
                    className="w-full py-4 bg-gradient-to-r from-purple-600 to-pink-600 hover:from-purple-700 hover:to-pink-700 rounded-xl font-bold text-lg text-white transition-all shadow-lg shadow-purple-600/30"
                  >
                    Start Voting
                  </button>
                )}

                {currentPhase === 'DAY_VOTING' && isAlive && (
                  <div>
                    <h3 className="text-lg font-bold text-purple-400 mb-4">🗳️ Vote to eliminate</h3>
                    {state.votes?.[playerId] ? (
                      <p className="text-center text-gray-400 py-4 bg-gray-700/50 rounded-xl">Vote submitted!</p>
                    ) : (
                      <div className="grid grid-cols-2 md:grid-cols-3 gap-3">
                        {alivePlayers.filter(p => p.id !== playerId && p.alive).map(player => (
                          <button
                            key={player.id}
                            onClick={() => handleVote(player.id)}
                            className="p-4 bg-gray-700 hover:bg-purple-600 transition-all rounded-xl font-medium text-white"
                          >
                            {player.username}
                          </button>
                        ))}
                      </div>
                    )}
                  </div>
                )}
              </div>
            )}
          </div>

          <div className="lg:col-span-1">
            <div className="bg-gray-800/80 backdrop-blur rounded-2xl p-6 border border-gray-700 sticky top-4">
              <div className="flex items-center justify-between mb-4">
                <h2 className="text-lg font-bold text-gray-300">Players</h2>
                <span className="px-3 py-1 bg-gray-700 rounded-full text-sm text-gray-300">{aliveCount} alive</span>
              </div>
              <div className="space-y-2">
                {alivePlayers.map((player) => {
                  const playerRole = allRoles.find(r => r.username === player.username)?.role
                  const isYou = player.id === playerId
                  return (
                    <div 
                      key={player.id}
                      className={`p-3 rounded-xl flex items-center gap-3 ${
                        isYou 
                          ? 'bg-gradient-to-r from-blue-900/50 to-purple-900/50 border border-blue-500/50' 
                          : 'bg-gray-700/50'
                      } ${!player.alive ? 'opacity-40' : ''}`}
                    >
                      <div className={`w-10 h-10 rounded-lg flex items-center justify-center font-bold text-white text-sm ${playerRole ? getRoleColor(playerRole) : 'bg-gray-600'}`}>
                        {player.username.charAt(0).toUpperCase()}
                      </div>
                      <div className="flex-1 min-w-0">
                        <p className="font-medium text-white truncate">
                          {player.username}
                          {isYou && <span className="ml-2 text-xs text-blue-400">(You)</span>}
                        </p>
                        {playerRole && playerRole !== Role.TOWN && (
                          <p className={`text-xs font-medium ${getRoleTextColor(playerRole)}`}>{playerRole}</p>
                        )}
                      </div>
                      {!player.alive && (
                        <span className="text-xs text-red-400">Dead</span>
                      )}
                    </div>
                  )
                })}
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  )
}

export default Game
