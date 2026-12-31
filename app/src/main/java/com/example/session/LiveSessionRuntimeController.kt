package com.example.session

import com.example.core.gameapi.GameRegistry
import com.example.domain.model.BotDifficulty
import com.example.domain.model.GameAnimationSpeed
import com.example.game.bot.BotPlayerCatalog
import com.example.game.codenames.CodenamesMatchState
import com.example.game.codenames.CodenamesTeamRole
import com.example.game.core.GameCommandWireCodec
import com.example.game.core.HpkeHiddenStateSealerHook
import com.example.game.core.LocalPrivateDraftController
import com.example.game.core.RoomAndGameStateMachine
import com.example.game.core.RoomGameCoordinator
import com.example.game.dotsandboxes.BoardEdge
import com.example.game.dotsandboxes.DotsAndBoxesBotAi
import com.example.game.dotsandboxes.DotsAndBoxesConfig
import com.example.game.dotsandboxes.DotsAndBoxesConstants
import com.example.game.dotsandboxes.DotsAndBoxesMatchState
import com.example.game.esmfamil.EsmFamilBinaryCodec
import com.example.game.esmfamil.EsmFamilCommand
import com.example.game.esmfamil.EsmFamilMatchState
import com.example.game.esmfamil.EsmFamilRoundPhase
import com.example.game.spy.SpyMatchState
import com.example.game.carddeck.DeckSlotRef
import com.example.game.battleship.BattleshipCommand
import com.example.game.battleship.BattleshipMatchState
import com.example.game.battleship.GridCell
import com.example.game.battleship.PlacedShip
import com.example.game.bluff.BluffCommand
import com.example.game.bluff.BluffMatchState
import com.example.game.golyapooch.GolYaPoochCommand
import com.example.game.golyapooch.GolYaPoochMatchState
import com.example.game.daberna.DabernaCommand
import com.example.game.daberna.DabernaMatchState
import com.example.game.daberna.DabernaPrizeType
import com.example.game.dastehjoor.DastehJoorCardInstance
import com.example.game.dastehjoor.DastehJoorDealer
import com.example.game.dastehjoor.DastehJoorState
import com.example.game.dastehjoor.DastehJoorStateMachine
import com.example.game.takhtehgachi.ChalkStroke
import com.example.game.takhtehgachi.TakhtehGachiState
import com.example.game.takhtehgachi.TakhtehGachiStrokeCodec
import com.example.game.takhtehgachi.TakhtehGachiWordBank
import com.example.game.takhtehgachi.TakhtehGachiWordSealer
import com.example.game.kahroba.KahrobaCommand
import com.example.game.kahroba.KahrobaGem
import com.example.game.kahroba.KahrobaMatchState
import com.example.game.trivia.TriviaCategory
import com.example.game.trivia.TriviaCommand
import com.example.game.trivia.TriviaLifeline
import com.example.game.trivia.TriviaMatchState
import com.example.game.carddeck.PlayingRank
import com.example.game.football.FootballCommand
import com.example.game.football.FootballMatchState
import com.example.game.carddeck.PlayingSuit
import com.example.game.chaharbarg.ChaharBargConfig
import com.example.game.chaharbarg.ChaharBargConstants
import com.example.game.chaharbarg.ChaharBargMatchState
import com.example.game.chess.ChessCommand
import com.example.game.chess.ChessMatchState
import com.example.game.chess.ChessPieceType
import com.example.game.haftkhabis.HaftKhabisConfig
import com.example.game.haftkhabis.HaftKhabisConstants
import com.example.game.haftkhabis.HaftKhabisMatchState
import com.example.game.hokm.HokmConfig
import com.example.game.hokm.HokmConstants
import com.example.game.hokm.HokmMatchState
import com.example.game.khafashi.KhafashiMatchState
import com.example.game.mafia.MafiaMatchState
import com.example.game.mafia.MafiaNightActionType
import com.example.game.mensch.MenschBotAi
import com.example.game.mensch.MenschConfig
import com.example.game.mensch.MenschConstants
import com.example.game.mensch.MenschMatchState
import com.example.game.pantomime.PantomimeCategory
import com.example.game.pantomime.PantomimeDifficulty
import com.example.game.pantomime.PantomimeState
import com.example.game.sheryadetnare.ReciteJudgeOutcome
import com.example.game.sheryadetnare.SherYadetNareState
import com.example.game.snakesandladders.SnakesAndLaddersState
import com.example.game.tajershahr.TajerShahrCommand
import com.example.game.tajershahr.TajerShahrState
import com.example.game.uno.UnoCardColor
import com.example.game.uno.UnoConfig
import com.example.game.uno.UnoConstants
import com.example.game.uno.UnoMatchState
import com.example.game.yogi.YogiMatchState
import com.example.governance.LobbySettings
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.governance.ReadyLockState
import com.example.governance.RoomGovernanceCodec
import com.example.governance.RoomGovernanceCommand
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomId
import com.example.governance.RoomPhase
import com.example.governance.RoomState
import com.example.raft.core.IdempotentActionExecutor
import com.example.raft.core.MembershipChangeResult
import com.example.raft.core.ProposalResult
import com.example.raft.core.RaftClock
import com.example.raft.core.RaftNode
import com.example.raft.core.RaftTimingConfig
import com.example.raft.core.SeededRaftRandom
import com.example.raft.model.ActionId
import com.example.raft.model.PayloadEnvelopeCodecException
import com.example.raft.model.RaftClusterConfig
import com.example.raft.model.RaftMessage
import com.example.raft.model.RaftNodeId
import com.example.raft.model.RaftRole
import com.example.raft.model.VersionedPayloadEnvelope
import com.example.raft.storage.InMemoryRaftStorage
import com.example.raft.storage.RaftStorage
import com.example.raft.transport.RaftTransport
import com.example.security.CryptoSecureRandom
import com.example.security.DeviceIdentityHandle
import com.example.security.HpkeKeyBindingAuth
import com.example.security.HpkePublicKey
import com.example.security.InMemoryPeerTrustStore
import com.example.security.PeerId
import com.example.security.PeerTrustStore
import com.example.security.PeerVerificationStatus
import com.example.security.PrivatePayloadSealer
import com.example.security.SecurityRandom
import com.example.session.games.SessionBotCoordinator
import com.example.session.games.SessionGameCommandHandler
import com.example.session.games.lifecycle.CardGameBotPacing
import com.example.session.games.lifecycle.ChaharBargLifecycleDriver
import com.example.session.games.lifecycle.DotsAndBoxesLifecycleDriver
import com.example.session.games.lifecycle.BattleshipLifecycleDriver
import com.example.session.games.lifecycle.BluffLifecycleDriver
import com.example.session.games.lifecycle.GolYaPoochLifecycleDriver
import com.example.session.games.lifecycle.DabernaLifecycleDriver
import com.example.session.games.lifecycle.DastehJoorLifecycleDriver
import com.example.session.games.lifecycle.TakhtehGachiLifecycleDriver
import com.example.session.games.lifecycle.KahrobaLifecycleDriver
import com.example.session.games.lifecycle.TriviaLifecycleDriver
import com.example.session.games.lifecycle.FootballLifecycleDriver
import com.example.session.games.lifecycle.ChessLifecycleDriver
import com.example.session.games.lifecycle.CodenamesLifecycleDriver
import com.example.session.games.lifecycle.HaftKhabisLifecycleDriver
import com.example.session.games.lifecycle.HokmLifecycleDriver
import com.example.session.games.lifecycle.MafiaLifecycleDriver
import com.example.session.games.lifecycle.MenschLifecycleDriver
import com.example.session.games.lifecycle.SpyLifecycleDriver
import com.example.session.games.lifecycle.UnoLifecycleDriver
import com.example.session.runtime.SessionTimerCoordinator
import com.example.session.runtime.SessionTimerInput
import com.example.session.snapshot.SessionSnapshotBuilder
import com.example.session.snapshot.SessionSnapshotInput
import com.example.session.social.SessionSocialManager
import com.example.transport.CompactJoinCode
import com.example.transport.DiscoveredRoom
import com.example.transport.ListeningEndpoint
import com.example.transport.LocalPeerTransport
import com.example.transport.PeerEndpointAddress
import com.example.transport.ReconnectBackoffPolicy
import com.example.transport.RoomAdvertisement
import com.example.transport.TransportConnectionId
import com.example.transport.TransportEvent
import com.example.transport.TransportKind
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * کنترلر زنده و تک‌نخی نشست آفلاین «جمع‌بازی» (Phase 7A Runtime Actor).
 *
 * تمام دستکاری‌های `RaftNode`، `RoomAndGameStateMachine`، `SessionSecurityManager` و
 * `LocalPrivateDraftController` به‌طور اکید روی یک نخ اختصاصی (Single-Threaded Actor Dispatcher)
 * سریال‌سازی می‌شوند تا هرگونه رقابت داده (Data Race) با نخ‌های خواندن/نوشتن سوکت کاملاً ناممکن باشد.
 */
internal object ChaharBargBotPacing {
    fun delayAfterMoveMs(
        speed: GameAnimationSpeed,
        isWaveOpening: Boolean,
        previousMoveWasCapture: Boolean
    ): Long = CardGameBotPacing.delayAfterMoveMs(
        speed = speed,
        isWaveOpening = isWaveOpening,
        previousMoveWasCapture = previousMoveWasCapture
    )
}

class LiveSessionRuntimeController(
    private val transport: LocalPeerTransport,
    private val gameRegistry: GameRegistry,
    private val localIdentityHandle: DeviceIdentityHandle,
    private val storageFactory: (RoomId) -> RaftStorage = { InMemoryRaftStorage() },
    val trustStore: PeerTrustStore = InMemoryPeerTrustStore(),
    private val clock: RaftClock = MonotonicSessionClock(),
    private val securityRandom: SecurityRandom = CryptoSecureRandom(),
    private val timingConfig: RaftTimingConfig = RaftTimingConfig(
        heartbeatIntervalMs = 55L,
        minElectionTimeoutMs = 180L,
        maxElectionTimeoutMs = 340L,
        leadershipTransferTimeoutMs = 1_200L
    ),
    private val tickIntervalMs: Long = 25L,
    private val reconnectPolicy: ReconnectBackoffPolicy = ReconnectBackoffPolicy(
        initialDelayMs = 120L,
        maxDelayMs = 2_000L,
        maxAttempts = 8
    ),
    private val localHpkeKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair =
        PrivatePayloadSealer.generateRecipientKeyPair(),
    private val disconnectGraceMs: Long = 10_000L
) {
    private val disconnectedSinceMs = LinkedHashMap<PeerId, Long>()
    private val disconnectProposedForPeer = LinkedHashSet<PeerId>()
    private val lastKeepAliveReplyMs = LinkedHashMap<TransportConnectionId, Long>()
    // Batch 3B: Actor-confined local secrets for Batch 3A commit-reveal / HPKE-sealed games (cleared on reset/shutdown).
    private data class KahrobaDealerSecret(
        val tier1Order: List<Int>,
        val tier2Order: List<Int>,
        val tier3Order: List<Int>,
        val salt: ByteArray,
        val nextIdxByTier: MutableMap<Int, Int>,
        val assignedBySeq: MutableMap<Long, Int>
    )
    private val localBattleshipFleets = LinkedHashMap<String, Pair<List<PlacedShip>, ByteArray>>()
    private val localGolYaPoochChoices = LinkedHashMap<String, Triple<Int, Boolean, ByteArray>>()
    private val localBluffHandCache = LinkedHashMap<String, Map<DeckSlotRef, com.example.game.carddeck.SecretCardSlotEntry>>()
    private val dealerBluffEntries = LinkedHashMap<String, Map<DeckSlotRef, com.example.game.carddeck.SecretCardSlotEntry>>()
    private val dealerKahrobaSecrets = LinkedHashMap<String, KahrobaDealerSecret>()
    private val localKahrobaBlindCache = LinkedHashMap<String, Int>()
    // Batch 3B: Actor-confined secrets for the final 5 sealed games + Snakes & Ladders commit-reveal RNG.
    private val localEsmFamilRoundSecrets = LinkedHashMap<String, Pair<Map<String, String>, ByteArray>>()
    private val dealerTriviaSecrets = LinkedHashMap<String, com.example.game.trivia.TriviaSealedQuestionBundle>()
    private val dealerSherYadetNareSecrets = LinkedHashMap<String, com.example.game.sheryadetnare.SherYadetNareSealedPromptBundle>()
    private data class DabernaDealerSecret(
        val fullOrder: List<Int>,
        val salt: ByteArray
    )
    private val dealerDabernaSecrets = LinkedHashMap<String, DabernaDealerSecret>()
    private data class KhafashiDealerSecret(
        val numberOrder: List<Int>,
        val missionIds: List<String>,
        val salt: ByteArray
    )
    private val dealerKhafashiSecrets = LinkedHashMap<String, KhafashiDealerSecret>()
    private val dealerSnakesSeeds = LinkedHashMap<String, Pair<Long, ByteArray>>()
    private fun clearBatch3LocalSecrets() {
        localBattleshipFleets.clear()
        localGolYaPoochChoices.clear()
        localBluffHandCache.clear()
        dealerBluffEntries.clear()
        dealerKahrobaSecrets.clear()
        localKahrobaBlindCache.clear()
        localEsmFamilRoundSecrets.clear()
        dealerTriviaSecrets.clear()
        dealerSherYadetNareSecrets.clear()
        dealerDabernaSecrets.clear()
        dealerKhafashiSecrets.clear()
        dealerSnakesSeeds.clear()
        dastehJoorDriver.clearSecrets()
        takhtehGachiDriver.clearSecrets()
    }
    private fun activeMatchSecretKey(): String? {
        val roomId = activeRoomId ?: return null
        val matchCount = stateMachine?.roomState?.completedMatchCount ?: return null
        return "${roomId.value}:m$matchCount"
    }
    val localPeerId: PeerId = localIdentityHandle.publicIdentity.peerId
    val localNodeId: RaftNodeId = localPeerId.toRaftNodeId()
    val localPlayerId: PlayerId = PlayerId(localPeerId.value)
    private val localHpkePublicKey: HpkePublicKey = localHpkeKeyPair.exportPublicKey()
    private val hpkeSealerHook = HpkeHiddenStateSealerHook()

    private val actorExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "JamBazi-SessionActor-${localPeerId.value.take(20)}").apply {
            isDaemon = true
        }
    }
    private val actorDispatcher = actorExecutor.asCoroutineDispatcher()
    private val actorExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable is CancellationException) return@CoroutineExceptionHandler
        lastErrorFa = "خطای غیرمنتظره در نشست زنده: ${throwable.message ?: throwable.javaClass.simpleName}"
    }
    private val actorScope = CoroutineScope(SupervisorJob() + actorDispatcher + actorExceptionHandler)

    private val securityManager = SessionSecurityManager(
        localIdentityHandle = localIdentityHandle,
        trustStore = trustStore,
        clock = clock,
        securityRandom = securityRandom
    )

    private val localDraftController = LocalPrivateDraftController(localPlayerId)
    private val actionSeq = AtomicLong(0L)

    private var phase: LiveSessionPhase = LiveSessionPhase.IDLE
    private var activeRoomId: RoomId? = null
    private var localDisplayName: String = ""
    private var localAvatarToken: String = ""
    private var listeningEndpoint: ListeningEndpoint? = null
    private var compactJoinCode: String? = null
    private var lastErrorFa: String? = null
    private var lastErrorIsTransientSecurity: Boolean = false
    private var lastErrorSetAtMs: Long = 0L
    private var lastSecurityAlert: SecurityAlertInfo? = null
    private var successfulReconnections: Long = 0L

    private var raftNode: RaftNode? = null
    private var stateMachine: RoomAndGameStateMachine? = null
    private var coordinator: RoomGameCoordinator? = null

    private data class PendingCreateRoom(
        val actionId: ActionId,
        val roomId: RoomId,
        val mode: RoomGovernanceMode,
        val displayName: String,
        val settings: LobbySettings
    )

    private data class PendingJoinerAdmission(
        val joinActionId: ActionId,
        val playerId: PlayerId,
        val peerId: PeerId,
        val displayName: String,
        var addNonVoterProposed: Boolean = false,
        var promoteProposed: Boolean = false,
        var joinRoomProposed: Boolean = false
    )

    private data class PendingOutboundForward(
        val actionId: ActionId,
        val envelope: VersionedPayloadEnvelope,
        var lastSentAtMs: Long = 0L
    )

    private var pendingCreateRoom: PendingCreateRoom? = null
    private data class PendingSoloSetup(
        val targetBotCount: Int,
        var autoStarted: Boolean = false
    )
    private var pendingSoloSetup: PendingSoloSetup? = null
    private var isSoloAiSession: Boolean = false
    private val botCoordinator = SessionBotCoordinator()
    private val dotsAndBoxesDriver = DotsAndBoxesLifecycleDriver(botCoordinator)
    private val chessDriver = ChessLifecycleDriver(botCoordinator)
    private val battleshipDriver = BattleshipLifecycleDriver(botCoordinator)
    private val footballDriver = FootballLifecycleDriver(botCoordinator)
    private val bluffDriver = BluffLifecycleDriver(botCoordinator)
    private val triviaDriver = TriviaLifecycleDriver(botCoordinator)
    private val golYaPoochDriver = GolYaPoochLifecycleDriver(botCoordinator)
    private val dabernaDriver = DabernaLifecycleDriver(botCoordinator)
    private val kahrobaDriver = KahrobaLifecycleDriver(botCoordinator)
    private val dastehJoorDriver = DastehJoorLifecycleDriver(botCoordinator)
    private val takhtehGachiDriver = TakhtehGachiLifecycleDriver(botCoordinator)
    private val menschDriver = MenschLifecycleDriver(botCoordinator)
    private val unoDriver = UnoLifecycleDriver(botCoordinator)
    private val haftKhabisDriver = HaftKhabisLifecycleDriver(botCoordinator)
    private val chaharBargDriver = ChaharBargLifecycleDriver(botCoordinator)
    private val hokmDriver = HokmLifecycleDriver(botCoordinator)
    private val spyDriver = SpyLifecycleDriver()
    private val mafiaDriver = MafiaLifecycleDriver()
    private val codenamesDriver = CodenamesLifecycleDriver()
    private val timerCoordinator = SessionTimerCoordinator()
    private val gameCommandHandler = SessionGameCommandHandler(
        localPlayerId = localPlayerId,
        activeRoomId = { activeRoomId },
        completedMatchCount = { stateMachine?.roomState?.completedMatchCount ?: 0 },
        nowMs = { clock.nowMs() },
        nextActionId = ::nextActionId,
        enqueueCommand = ::enqueueCommandOnActor,
        publishSnapshot = ::publishSnapshot,
        dotsAndBoxesState = { stateMachine?.activeGameStateAs(DotsAndBoxesMatchState::class.java) },
        menschState = { stateMachine?.activeGameStateAs(MenschMatchState::class.java) },
        spyState = { stateMachine?.activeGameStateAs(SpyMatchState::class.java) },
        codenamesState = { stateMachine?.activeGameStateAs(CodenamesMatchState::class.java) },
        unoState = { stateMachine?.activeGameStateAs(UnoMatchState::class.java) },
        haftKhabisState = { stateMachine?.activeGameStateAs(HaftKhabisMatchState::class.java) },
        chaharBargState = { stateMachine?.activeGameStateAs(ChaharBargMatchState::class.java) },
        khafashiState = { stateMachine?.activeGameStateAs(KhafashiMatchState::class.java) },
        yogiState = { stateMachine?.activeGameStateAs(YogiMatchState::class.java) },
        hokmState = { stateMachine?.activeGameStateAs(HokmMatchState::class.java) },
        currentEsmFamilState = ::currentEsmFamilState,
        resolveUnoCard = { roomId, uno, slotRef ->
            unoDriver.resolveOrOpenLocalCard(
                roomId = roomId,
                matchState = uno,
                localPlayerId = localPlayerId,
                localHpkeKeyPair = localHpkeKeyPair,
                sealerHook = hpkeSealerHook,
                slotRef = slotRef
            )
        },
        openUnoHand = { roomId, uno ->
            unoDriver.openAndCacheLocalHand(
                roomId = roomId,
                matchState = uno,
                localPlayerId = localPlayerId,
                localHpkeKeyPair = localHpkeKeyPair,
                sealerHook = hpkeSealerHook
            )
        },
        resolveHaftKhabisCard = { roomId, hk, slotRef ->
            haftKhabisDriver.resolveOrOpenLocalCard(
                roomId = roomId,
                matchState = hk,
                localPlayerId = localPlayerId,
                localHpkeKeyPair = localHpkeKeyPair,
                sealerHook = hpkeSealerHook,
                slotRef = slotRef
            )
        },
        resolveChaharBargCard = { roomId, cb, slotRef ->
            chaharBargDriver.resolveOrOpenLocalCard(
                roomId = roomId,
                matchState = cb,
                localPlayerId = localPlayerId,
                localHpkeKeyPair = localHpkeKeyPair,
                sealerHook = hpkeSealerHook,
                slotRef = slotRef
            )
        },
        resolveHokmCardAndHand = { roomId, hokm, slotRef ->
            hokmDriver.resolveOrOpenLocalCardAndHand(
                roomId = roomId,
                matchState = hokm,
                localPlayerId = localPlayerId,
                localHpkeKeyPair = localHpkeKeyPair,
                sealerHook = hpkeSealerHook,
                slotRef = slotRef
            )
        },
        updateLocalDraftEntry = { category, value -> localDraftController.updateAnswer(category, value) },
        lockDraftForFlush = { roundIndex -> localDraftController.lockForFlush(roundIndex) },
        snapshotDraftEntries = { localDraftController.snapshot().entries },
        onRoundFlushed = { roundIndex -> flushedRounds += roundIndex },
        buildEsmFamilCommitHash = ::buildAndStoreEsmFamilCommitHashOnActor,
        mafiaState = { stateMachine?.activeGameStateAs(MafiaMatchState::class.java) },
        dealerHpkePublicKey = { if (it == localPlayerId) localHpkePublicKey else verifiedHpkePublicKeys[it] },
        pantomimeState = { stateMachine?.activeGameStateAs(PantomimeState::class.java) },
        snakesAndLaddersState = { stateMachine?.activeGameStateAs(SnakesAndLaddersState::class.java) },
        sherYadetNareState = { stateMachine?.activeGameStateAs(SherYadetNareState::class.java) },
        tajerShahrState = { stateMachine?.activeGameStateAs(TajerShahrState::class.java) },
        chessState = { stateMachine?.activeGameStateAs(ChessMatchState::class.java) },
        battleshipState = { stateMachine?.activeGameStateAs(BattleshipMatchState::class.java) },
        footballState = { stateMachine?.activeGameStateAs(FootballMatchState::class.java) },
        bluffState = { stateMachine?.activeGameStateAs(BluffMatchState::class.java) },
        triviaState = { stateMachine?.activeGameStateAs(TriviaMatchState::class.java) },
        golYaPoochState = { stateMachine?.activeGameStateAs(GolYaPoochMatchState::class.java) },
        dabernaState = { stateMachine?.activeGameStateAs(DabernaMatchState::class.java) },
        kahrobaState = { stateMachine?.activeGameStateAs(KahrobaMatchState::class.java) },
        dastehJoorState = { stateMachine?.activeGameStateAs(DastehJoorState::class.java) },
        takhtehGachiState = { stateMachine?.activeGameStateAs(TakhtehGachiState::class.java) }
    )
    private val lastBotGovProposedMs = HashMap<String, Long>()
    private var joiningAsGuest: Boolean = false
    private var joinRequestActionId: ActionId? = null
    private var joinTargetHostPeerId: PeerId? = null
    private var joinTargetAddress: PeerEndpointAddress? = null
    private var lastJoinRequestSentAtMs: Long = 0L
    private var lastDirectoryGossipAtMs: Long = 0L

    private val discoveredRoomsMap = LinkedHashMap<RoomId, DiscoveredRoom>()
    private val knownPeerEndpoints = LinkedHashMap<PeerId, PeerEndpointAddress.TcpAddress>()
    private val peerNames = LinkedHashMap<PeerId, String>()
    private val peerAvatarTokens = LinkedHashMap<PlayerId, String>()
    private val socialManager = SessionSocialManager()
    private val seenSocialEventIds = LinkedHashSet<String>()
    private val socialSeq = AtomicLong(0L)
    private var lastOutboundReactionMs: Long = Long.MIN_VALUE
    private var lastOutboundChatMs: Long = Long.MIN_VALUE
    private var lastOutboundEmoteMs: Long = Long.MIN_VALUE
    private val lastInboundReactionMsByPeer = HashMap<PeerId, Long>()
    private val lastInboundChatMsByPeer = HashMap<PeerId, Long>()
    private val lastInboundEmoteMsByPeer = HashMap<PeerId, Long>()
    private val pendingAdmissions = LinkedHashMap<PeerId, PendingJoinerAdmission>()
    private val pendingForwards = LinkedHashMap<ActionId, PendingOutboundForward>()
    private val reconnectJobs = LinkedHashMap<PeerId, Job>()
    private val reconnectAttempts = LinkedHashMap<PeerId, Int>()
    private val connectingPeerIds = HashSet<PeerId>()
    private val connectingPeerByConn = HashMap<TransportConnectionId, PeerId>()
    private val flushedRounds = HashSet<Int>()
    private var lastObservedRoundIndex: Int = 0
    private val verifiedHpkePublicKeys = LinkedHashMap<PlayerId, HpkePublicKey>().apply {
        put(localPlayerId, localHpkePublicKey)
    }
    private val helloReceivedFromPeers = HashSet<PeerId>()
    private var extraSecurityRejectionsCount: Long = 0L

    private var eventCollectorJob: Job? = null
    private var tickLoopJob: Job? = null
    private val isShutDown = AtomicBoolean(false)

    private val _monotonicClockMs = MutableStateFlow(clock.nowMs())
    val monotonicClockMs: StateFlow<Long> = _monotonicClockMs.asStateFlow()
    private var lastUiClockEmitMs: Long = Long.MIN_VALUE

    private val _uiState = MutableStateFlow(buildUiSnapshot())
    val uiState: StateFlow<LiveSessionUiSnapshot> = _uiState.asStateFlow()

    /**
     * انتقال ایمن پیام‌های خروجی `RaftNode` به کانال رمزنگاری‌شده `JBS1` هر همتا.
     * صرفاً روی نخ تک‌رشته‌ای اکتور فراخوانی می‌شود.
     */
    private val encryptedRaftTransport = object : RaftTransport {
        override fun send(from: RaftNodeId, to: RaftNodeId, message: RaftMessage) {
            val targetPeerId = PeerId(to.value)
            val sealed = securityManager.sealForPeer(
                peerId = targetPeerId,
                message = EncryptedSessionMessage.RaftRpc(message)
            ) ?: return
            val (connId, wireBytes) = sealed
            actorScope.launch {
                transport.sendFrame(connId, wireBytes)
            }
        }
    }

    init {
        eventCollectorJob = actorScope.launch {
            transport.events.collect { event ->
                handleTransportEventOnActor(event)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Public Phase 7B-ready Intents (all serialized onto actorDispatcher)
    // -------------------------------------------------------------------------

    suspend fun createRoom(
        roomId: RoomId,
        displayName: String,
        mode: RoomGovernanceMode,
        settings: LobbySettings,
        avatarToken: String = ""
    ): Result<ListeningEndpoint> = onActor {
        check(!isShutDown.get()) { "LiveSessionRuntimeController is shut down" }
        phase = LiveSessionPhase.STARTING_ROOM
        activeRoomId = roomId
        localDisplayName = displayName.trim().ifEmpty { "بازیکن" }
        localAvatarToken = avatarToken.trim()
        if (localAvatarToken.isNotEmpty()) {
            peerAvatarTokens[localPlayerId] = localAvatarToken
        }
        joiningAsGuest = false
        securityManager.setActiveRoom(roomId)

        val ad = RoomAdvertisement(
            roomId = roomId,
            roomDisplayName = "اتاق $localDisplayName",
            port = 0
        )
        val endpoint = transport.startServer(ad).getOrElse { err ->
            phase = LiveSessionPhase.IDLE
            lastErrorFa = "خطا در راه‌اندازی سرور محلی: ${err.message}"
            publishSnapshot()
            return@onActor Result.failure(err)
        }
        listeningEndpoint = endpoint
        compactJoinCode = if (endpoint.transportKind == TransportKind.ONLINE_RELAY && !endpoint.roomCode.isNullOrBlank()) {
            endpoint.roomCode
        } else {
            CompactJoinCode.encode(endpoint.advertisedHost, endpoint.port, roomId).getOrNull()
        }

        initializeRaftAndStateMachine(
            roomId = roomId,
            initialClusterConfig = RaftClusterConfig.fixedVoters(listOf(localNodeId))
        )
        pendingCreateRoom = PendingCreateRoom(
            actionId = nextActionId("create-room"),
            roomId = roomId,
            mode = mode,
            displayName = localDisplayName,
            settings = settings
        )
        phase = LiveSessionPhase.ACTIVE
        startTickLoopIfNeeded()
        publishSnapshot()
        Result.success(endpoint)
    }

    fun setBotThinkSpeed(speed: GameAnimationSpeed) {
        botCoordinator.setAnimationSpeed(speed)
    }

    fun setBotDifficulty(difficulty: BotDifficulty) {
        botCoordinator.setBotDifficulty(difficulty)
    }

    fun setBotsPaused(paused: Boolean) {
        botCoordinator.setPaused(paused)
    }

    suspend fun replaySoloChaharBargMatch(): Result<ActionId> = replaySoloMatch()

    suspend fun replaySoloMatch(): Result<ActionId> = onActor {
        val room = stateMachine?.roomState
            ?: return@onActor Result.failure(IllegalStateException("اتاق فعالی وجود ندارد."))
        val botCount = room.activeParticipants.count { BotPlayerCatalog.isBotPlayerId(it.playerId) }
            .coerceAtLeast(1)
        pendingSoloSetup = PendingSoloSetup(targetBotCount = botCount, autoStarted = false)
        chaharBargDriver.reset()
        haftKhabisDriver.reset()
        unoDriver.reset()
        dotsAndBoxesDriver.reset()
        chessDriver.reset()
        battleshipDriver.reset()
        footballDriver.reset()
        bluffDriver.reset()
        triviaDriver.reset()
        golYaPoochDriver.reset()
        dabernaDriver.reset()
        kahrobaDriver.reset()
        dastehJoorDriver.reset()
        takhtehGachiDriver.reset()
        hokmDriver.reset()
        menschDriver.reset()
        mafiaDriver.reset()
        clearBatch3LocalSecrets()
        socialManager.clearEmotes()
        botCoordinator.clearForRematch()
        val resolvedGameId = stateMachine?.activeGameId
            ?: room.settings?.selectedGameId
            ?: ChaharBargConstants.GAME_ID
        val actionId = nextActionId("replay-solo")
        enqueueCommandOnActor(
            actionId,
            RoomGovernanceCodec.encodeToEnvelope(RoomGovernanceCommand.CompleteMatch(gameId = resolvedGameId))
        )
        publishSnapshot()
        Result.success(actionId)
    }

    suspend fun createSoloChaharBargRoom(
        roomId: RoomId,
        displayName: String,
        avatarToken: String = "",
        botCount: Int = 1,
        config: ChaharBargConfig = ChaharBargConfig()
    ): Result<ListeningEndpoint> = createSoloGameRoom(
        roomId = roomId,
        gameId = ChaharBargConstants.GAME_ID,
        customOptions = config.toRawConfigMap(),
        displayName = displayName,
        avatarToken = avatarToken,
        botCount = botCount,
        maxBotsAllowed = ChaharBargConstants.MAX_PLAYERS - 1
    )

    suspend fun createSoloHaftKhabisRoom(
        roomId: RoomId,
        displayName: String,
        avatarToken: String = "",
        botCount: Int = 3,
        config: HaftKhabisConfig = HaftKhabisConfig()
    ): Result<ListeningEndpoint> = createSoloGameRoom(
        roomId = roomId,
        gameId = HaftKhabisConstants.GAME_ID,
        customOptions = config.toRawConfigMap(),
        displayName = displayName,
        avatarToken = avatarToken,
        botCount = botCount,
        maxBotsAllowed = minOf(BotPlayerCatalog.catalog.size, HaftKhabisConstants.MAX_PLAYERS - 1)
    )

    suspend fun createSoloUnoRoom(
        roomId: RoomId,
        displayName: String,
        avatarToken: String = "",
        botCount: Int = 3,
        config: UnoConfig = UnoConfig()
    ): Result<ListeningEndpoint> = createSoloGameRoom(
        roomId = roomId,
        gameId = UnoConstants.GAME_ID,
        customOptions = config.toRawConfigMap(),
        displayName = displayName,
        avatarToken = avatarToken,
        botCount = botCount,
        maxBotsAllowed = minOf(BotPlayerCatalog.catalog.size, UnoConstants.MAX_PLAYERS - 1)
    )

    suspend fun createSoloDotsAndBoxesRoom(
        roomId: RoomId,
        displayName: String,
        avatarToken: String = "",
        botCount: Int = 1,
        config: DotsAndBoxesConfig = DotsAndBoxesConfig()
    ): Result<ListeningEndpoint> = createSoloGameRoom(
        roomId = roomId,
        gameId = DotsAndBoxesConstants.GAME_ID,
        customOptions = config.toRawConfigMap(),
        displayName = displayName,
        avatarToken = avatarToken,
        botCount = botCount,
        maxBotsAllowed = minOf(BotPlayerCatalog.catalog.size, DotsAndBoxesConstants.MAX_PLAYERS - 1)
    )

    suspend fun createSoloHokmRoom(
        roomId: RoomId,
        displayName: String,
        avatarToken: String = "",
        botCount: Int = 3,
        config: HokmConfig = HokmConfig()
    ): Result<ListeningEndpoint> = createSoloGameRoom(
        roomId = roomId,
        gameId = HokmConstants.GAME_ID,
        customOptions = config.toRawConfigMap(),
        displayName = displayName,
        avatarToken = avatarToken,
        botCount = botCount,
        maxBotsAllowed = minOf(BotPlayerCatalog.catalog.size, HokmConstants.MAX_PLAYERS - 1)
    )

    suspend fun createSoloMenschRoom(
        roomId: RoomId,
        displayName: String,
        avatarToken: String = "",
        botCount: Int = 3,
        config: MenschConfig = MenschConfig()
    ): Result<ListeningEndpoint> = createSoloGameRoom(
        roomId = roomId,
        gameId = MenschConstants.GAME_ID,
        customOptions = config.toRawConfigMap(),
        displayName = displayName,
        avatarToken = avatarToken,
        botCount = botCount,
        maxBotsAllowed = minOf(BotPlayerCatalog.catalog.size, MenschConstants.MAX_PLAYERS - 1)
    )

    private suspend fun createSoloGameRoom(
        roomId: RoomId,
        gameId: String,
        customOptions: Map<String, String>,
        displayName: String,
        avatarToken: String,
        botCount: Int,
        maxBotsAllowed: Int
    ): Result<ListeningEndpoint> {
        val clampedBots = botCount.coerceIn(1, maxBotsAllowed.coerceAtLeast(1))
        val totalSeats = 1 + clampedBots
        val resolvedName = displayName.trim().ifEmpty { "شما" }
        onActor {
            isSoloAiSession = true
            pendingSoloSetup = PendingSoloSetup(targetBotCount = clampedBots)
        }
        return createRoom(
            roomId = roomId,
            displayName = resolvedName,
            mode = RoomGovernanceMode.PLAYER_HOST,
            settings = LobbySettings(
                selectedGameId = gameId,
                maxPlayers = totalSeats,
                minPlayersToStart = totalSeats,
                customOptions = customOptions
            ),
            avatarToken = avatarToken
        )
    }

    suspend fun addLobbyBotPlayer(): Result<ActionId> = onActor {
        val room = stateMachine?.roomState
            ?: return@onActor Result.failure(IllegalStateException("اتاق فعالی وجود ندارد."))
        if (room.phase != RoomPhase.LOBBY) {
            return@onActor Result.failure(IllegalStateException("افزودن ربات فقط در لابی امکان‌پذیر است."))
        }
        val settings = room.settings
            ?: return@onActor Result.failure(IllegalStateException("تنظیمات اتاق هنوز آماده نیست."))
        val gameMax = when (settings.selectedGameId) {
            ChaharBargConstants.GAME_ID -> ChaharBargConstants.MAX_PLAYERS
            HaftKhabisConstants.GAME_ID -> HaftKhabisConstants.MAX_PLAYERS
            UnoConstants.GAME_ID -> UnoConstants.MAX_PLAYERS
            DotsAndBoxesConstants.GAME_ID -> DotsAndBoxesConstants.MAX_PLAYERS
            HokmConstants.GAME_ID -> HokmConstants.MAX_PLAYERS
            MenschConstants.GAME_ID -> MenschConstants.MAX_PLAYERS
            else -> return@onActor Result.failure(
                IllegalStateException("ربات هوشمند برای بازی‌های منچ، حکم، چهاربرگ، هفت خبیث، اونو و نقطه و خط فعال است.")
            )
        }
        val occupiedCount = room.seatedParticipants.size
        val maxAllowed = minOf(settings.maxPlayers, gameMax)
        if (occupiedCount >= maxAllowed) {
            return@onActor Result.failure(IllegalStateException("تمام صندلی‌های مجاز اتاق پر شده‌اند."))
        }
        val bot = BotPlayerCatalog.nextAvailableBot(room.participants.keys)
            ?: return@onActor Result.failure(IllegalStateException("حداکثر تعداد ربات‌های مجاز اضافه شده است."))
        peerAvatarTokens[bot.playerId] = bot.avatarToken
        val actionId = nextActionId("add-bot")
        enqueueCommandOnActor(
            actionId,
            RoomGovernanceCodec.encodeToEnvelope(
                RoomGovernanceCommand.JoinRoom(
                    playerId = bot.playerId,
                    nodeId = bot.nodeId,
                    displayName = bot.displayNameFa
                )
            )
        )
        publishSnapshot()
        Result.success(actionId)
    }

    suspend fun removeLobbyBotPlayer(botPlayerId: PlayerId): Result<ActionId> = onActor {
        if (!BotPlayerCatalog.isBotPlayerId(botPlayerId)) {
            return@onActor Result.failure(IllegalArgumentException("بازیکن انتخاب‌شده ربات نیست."))
        }
        val room = stateMachine?.roomState
            ?: return@onActor Result.failure(IllegalStateException("اتاق فعالی وجود ندارد."))
        val existing = room.participants[botPlayerId]
        if (existing == null || !existing.occupiesSeat) {
            return@onActor Result.failure(IllegalStateException("این ربات در اتاق حضور ندارد."))
        }
        val actionId = nextActionId("remove-bot")
        enqueueCommandOnActor(
            actionId,
            RoomGovernanceCodec.encodeToEnvelope(
                RoomGovernanceCommand.LeaveRoom(playerId = botPlayerId)
            )
        )
        publishSnapshot()
        Result.success(actionId)
    }

    suspend fun startDiscovery(): Result<Unit> = onActor {
        check(!isShutDown.get()) { "LiveSessionRuntimeController is shut down" }
        val res = transport.startDiscovery()
        if (res.isSuccess && phase == LiveSessionPhase.IDLE) {
            phase = LiveSessionPhase.DISCOVERING
        }
        publishSnapshot()
        res
    }

    suspend fun stopDiscovery() = onActor {
        transport.stopDiscovery()
        if (phase == LiveSessionPhase.DISCOVERING) {
            phase = LiveSessionPhase.IDLE
        }
        publishSnapshot()
    }

    suspend fun joinDiscoveredRoom(
        room: DiscoveredRoom,
        displayName: String,
        avatarToken: String = ""
    ): Result<TransportConnectionId> = joinEndpointInternal(
        roomId = room.roomId,
        endpointAddress = room.endpointAddress,
        displayName = displayName,
        avatarToken = avatarToken
    )

    suspend fun joinByAddressOrCode(
        rawInput: String,
        displayName: String,
        fallbackRoomId: RoomId? = null,
        avatarToken: String = ""
    ): Result<TransportConnectionId> {
        val parsed = CompactJoinCode.decode(rawInput).getOrElse { return Result.failure(it) }
        val targetRoomId = parsed.roomId ?: fallbackRoomId
            ?: return Result.failure(IllegalArgumentException("RoomId is required when joining via bare IP:Port"))
        return joinEndpointInternal(
            roomId = targetRoomId,
            endpointAddress = PeerEndpointAddress.TcpAddress(parsed.host, parsed.port),
            displayName = displayName,
            avatarToken = avatarToken
        )
    }

    suspend fun confirmPeerSas(peerId: PeerId): Result<Unit> = onActor {
        val outcomes = securityManager.confirmPeerSas(peerId)
        if (outcomes.isEmpty()) {
            return@onActor Result.failure(IllegalStateException("No pending SAS verification for peer ${peerId.value}"))
        }
        processSecurityOutcomesOnActor(outcomes)
        publishSnapshot()
        Result.success(Unit)
    }

    suspend fun rejectPeerSas(peerId: PeerId) = onActor {
        val connId = securityManager.rejectPeerSas(peerId)
        if (connId != null) {
            transport.closeConnection(connId, "SAS_REJECTED")
        }
        publishSnapshot()
    }

    suspend fun setReady(ready: Boolean): Result<ActionId> = submitGovernanceCommand(
        prefix = "ready",
        command = RoomGovernanceCommand.SetPlayerReady(playerId = localPlayerId, ready = ready)
    )

    suspend fun updateLobbySettings(newSettings: LobbySettings): Result<ActionId> = submitGovernanceCommand(
        prefix = "settings",
        command = RoomGovernanceCommand.UpdateLobbySettings(
            actorPlayerId = localPlayerId,
            newSettings = newSettings
        )
    )

    suspend fun kickPlayer(targetPlayerId: PlayerId): Result<ActionId> = submitGovernanceCommand(
        prefix = "kick",
        command = RoomGovernanceCommand.KickPlayer(
            actorPlayerId = localPlayerId,
            targetPlayerId = targetPlayerId
        )
    )

    suspend fun transferHumanHost(targetPlayerId: PlayerId): Result<ActionId> = submitGovernanceCommand(
        prefix = "transfer-host",
        command = RoomGovernanceCommand.TransferHumanHost(
            actorPlayerId = localPlayerId,
            targetPlayerId = targetPlayerId
        )
    )

    suspend fun completeMatchReturnToLobby(
        gameId: String? = null
    ): Result<ActionId> = onActor {
        val resolvedGameId = gameId
            ?: stateMachine?.activeGameId
            ?: stateMachine?.roomState?.settings?.selectedGameId
            ?: com.example.game.esmfamil.EsmFamilConstants.GAME_ID
        val actionId = nextActionId("complete-match")
        enqueueCommandOnActor(
            actionId,
            RoomGovernanceCodec.encodeToEnvelope(RoomGovernanceCommand.CompleteMatch(gameId = resolvedGameId))
        )
        publishSnapshot()
        Result.success(actionId)
    }

    suspend fun dismissSecurityAlert() = onActor {
        lastSecurityAlert = null
        publishSnapshot()
    }

    suspend fun clearError() = onActor {
        lastErrorFa = null
        lastErrorIsTransientSecurity = false
        publishSnapshot()
    }

    suspend fun startGame(): Result<ActionId> = onActor {
        val room = stateMachine?.roomState
        val selectedGameId = room?.settings?.selectedGameId
        if (room != null && selectedGameId != null) {
            val plugin = gameRegistry.findById(selectedGameId)
            val activeCount = room.activeParticipants.size
            if (plugin != null) {
                val limit = plugin.metadata.playerLimit
                if (activeCount < limit.minPlayers || activeCount > limit.maxPlayers) {
                    val msg = "بازی «${plugin.metadata.titleFa}» برای ${com.example.core.util.PersianDigits.formatPlayerRange(limit.minPlayers, limit.maxPlayers)} طراحی شده است (بازیکنان فعال فعلی: ${com.example.core.util.PersianDigits.format(activeCount)} نفر)."
                    lastErrorFa = msg
                    publishSnapshot()
                    return@onActor Result.failure(IllegalStateException(msg))
                }
                val configValidation = plugin.validateConfig(room.settings.customOptions, activeCount)
                if (configValidation is com.example.core.gameapi.ConfigValidationResult.Invalid) {
                    val msg = configValidation.errorsFa.firstOrNull()
                        ?: "تنظیمات انتخاب‌شده با تعداد بازیکنان فعلی اتاق همخوانی ندارد."
                    lastErrorFa = msg
                    publishSnapshot()
                    return@onActor Result.failure(IllegalStateException(msg))
                }
            }
        }
        val actionId = nextActionId("start-match")
        enqueueCommandOnActor(
            actionId,
            RoomGovernanceCodec.encodeToEnvelope(RoomGovernanceCommand.StartMatch(actorPlayerId = localPlayerId))
        )
        publishSnapshot()
        Result.success(actionId)
    }

    suspend fun claimDotsAndBoxesEdge(edge: BoardEdge): Result<ActionId> = onActor {
        gameCommandHandler.claimDotsAndBoxesEdge(edge)
    }

    suspend fun rollMenschDice(): Result<ActionId> = onActor {
        gameCommandHandler.rollMenschDice()
    }

    suspend fun moveMenschPawn(pawnIndex: Int): Result<ActionId> = onActor {
        gameCommandHandler.moveMenschPawn(pawnIndex)
    }

    suspend fun acknowledgeSpyRoleSeen(): Result<ActionId> = onActor {
        gameCommandHandler.acknowledgeSpyRoleSeen()
    }

    suspend fun startSpyAccusationVote(accusedPlayerId: PlayerId): Result<ActionId> = onActor {
        gameCommandHandler.startSpyAccusationVote(accusedPlayerId)
    }

    suspend fun castSpyVote(suspectPlayerId: PlayerId?): Result<ActionId> = onActor {
        gameCommandHandler.castSpyVote(suspectPlayerId)
    }

    suspend fun submitSpyLocationGuess(locationId: String): Result<ActionId> = onActor {
        gameCommandHandler.submitSpyLocationGuess(locationId)
    }

    suspend fun advanceSpyAfterRoundReveal(): Result<ActionId> = onActor {
        gameCommandHandler.advanceSpyAfterRoundReveal()
    }

    suspend fun sheriffShootSpy(targetPlayerId: PlayerId): Result<ActionId> = onActor {
        gameCommandHandler.sheriffShootSpy(targetPlayerId)
    }

    suspend fun submitMrWhiteWordGuess(guessedWordFa: String): Result<ActionId> = onActor {
        gameCommandHandler.submitMrWhiteWordGuess(guessedWordFa)
    }

    suspend fun acknowledgeMafiaRoleSeen(): Result<ActionId> = onActor {
        gameCommandHandler.acknowledgeMafiaRoleSeen()
    }

    suspend fun advanceMafiaDiscussion(): Result<ActionId> = onActor {
        gameCommandHandler.advanceMafiaDiscussion()
    }

    suspend fun castMafiaDayVote(targetPlayerId: PlayerId?): Result<ActionId> = onActor {
        gameCommandHandler.castMafiaDayVote(targetPlayerId)
    }

    suspend fun finishMafiaDefense(): Result<ActionId> = onActor {
        gameCommandHandler.finishMafiaDefense()
    }

    suspend fun castMafiaEliminationVote(eliminate: Boolean): Result<ActionId> = onActor {
        gameCommandHandler.castMafiaEliminationVote(eliminate)
    }

    suspend fun submitMafiaNightAction(
        actionType: MafiaNightActionType,
        targetPlayerId: PlayerId?
    ): Result<ActionId> = onActor {
        gameCommandHandler.submitMafiaNightAction(actionType, targetPlayerId)
    }

    suspend fun advanceMafiaMorningReport(): Result<ActionId> = onActor {
        gameCommandHandler.advanceMafiaMorningReport()
    }

    suspend fun assignCodenamesRole(targetPlayerId: PlayerId, role: CodenamesTeamRole): Result<ActionId> = onActor {
        gameCommandHandler.assignCodenamesRole(targetPlayerId, role)
    }

    suspend fun autoAssignCodenamesTeams(): Result<ActionId> = onActor {
        gameCommandHandler.autoAssignCodenamesTeams()
    }

    suspend fun lockCodenamesTeamsAndDeal(): Result<ActionId> = onActor {
        gameCommandHandler.lockCodenamesTeamsAndDeal()
    }

    suspend fun submitCodenamesClue(clueWordFa: String, count: Int): Result<ActionId> = onActor {
        gameCommandHandler.submitCodenamesClue(clueWordFa, count)
    }

    suspend fun toggleCodenamesCardSuggestion(cardIndex: Int): Result<ActionId> = onActor {
        gameCommandHandler.toggleCodenamesCardSuggestion(cardIndex)
    }

    suspend fun confirmCodenamesCardGuess(cardIndex: Int): Result<ActionId> = onActor {
        gameCommandHandler.confirmCodenamesCardGuess(cardIndex)
    }

    suspend fun endCodenamesGuessTurn(): Result<ActionId> = onActor {
        gameCommandHandler.endCodenamesGuessTurn()
    }

    suspend fun chooseOpeningUnoWildColor(chosenColor: UnoCardColor): Result<ActionId> = onActor {
        gameCommandHandler.chooseOpeningUnoWildColor(chosenColor)
    }

    suspend fun playUnoCard(
        slotRef: DeckSlotRef,
        chosenWildColor: UnoCardColor? = null,
        swapTargetPlayerId: PlayerId? = null
    ): Result<ActionId> = onActor {
        gameCommandHandler.playUnoCard(slotRef, chosenWildColor, swapTargetPlayerId)
    }

    suspend fun playUnoDiscardAll(slotRef: DeckSlotRef): Result<ActionId> = onActor {
        gameCommandHandler.playUnoDiscardAll(slotRef)
    }

    suspend fun chooseUnoColorRouletteColor(chosenColor: UnoCardColor): Result<ActionId> = onActor {
        gameCommandHandler.chooseUnoColorRouletteColor(chosenColor)
    }

    suspend fun drawUnoCard(): Result<ActionId> = onActor {
        gameCommandHandler.drawUnoCard()
    }

    suspend fun playDrawnUnoCard(
        chosenWildColor: UnoCardColor? = null,
        swapTargetPlayerId: PlayerId? = null
    ): Result<ActionId> = onActor {
        gameCommandHandler.playDrawnUnoCard(chosenWildColor, swapTargetPlayerId)
    }

    suspend fun passAfterUnoDraw(): Result<ActionId> = onActor {
        gameCommandHandler.passAfterUnoDraw()
    }

    suspend fun acceptUnoPenalty(): Result<ActionId> = onActor {
        gameCommandHandler.acceptUnoPenalty()
    }

    suspend fun callUno(): Result<ActionId> = onActor {
        gameCommandHandler.callUno()
    }

    suspend fun catchForgotUno(targetPlayerId: PlayerId): Result<ActionId> = onActor {
        gameCommandHandler.catchForgotUno(targetPlayerId)
    }

    suspend fun challengeWildDrawFour(): Result<ActionId> = onActor {
        gameCommandHandler.challengeWildDrawFour()
    }

    suspend fun declineWildDrawFourChallenge(): Result<ActionId> = onActor {
        gameCommandHandler.declineWildDrawFourChallenge()
    }

    suspend fun advanceUnoAfterRoundResults(): Result<ActionId> = onActor {
        gameCommandHandler.advanceUnoAfterRoundResults()
    }

    suspend fun chooseOpeningHaftKhabisSuit(chosenSuit: PlayingSuit): Result<ActionId> = onActor {
        gameCommandHandler.chooseOpeningHaftKhabisSuit(chosenSuit)
    }

    suspend fun playHaftKhabisCard(
        slotRef: DeckSlotRef,
        chosenWildSuit: PlayingSuit? = null,
        penaltyTargetPlayerId: PlayerId? = null
    ): Result<ActionId> = onActor {
        gameCommandHandler.playHaftKhabisCard(slotRef, chosenWildSuit, penaltyTargetPlayerId)
    }

    suspend fun drawHaftKhabisCard(): Result<ActionId> = onActor {
        gameCommandHandler.drawHaftKhabisCard()
    }

    suspend fun playDrawnHaftKhabisCard(
        chosenWildSuit: PlayingSuit? = null,
        penaltyTargetPlayerId: PlayerId? = null
    ): Result<ActionId> = onActor {
        gameCommandHandler.playDrawnHaftKhabisCard(chosenWildSuit, penaltyTargetPlayerId)
    }

    suspend fun passAfterHaftKhabisDraw(): Result<ActionId> = onActor {
        gameCommandHandler.passAfterHaftKhabisDraw()
    }

    suspend fun acceptHaftKhabisPenalty(): Result<ActionId> = onActor {
        gameCommandHandler.acceptHaftKhabisPenalty()
    }

    suspend fun callHaftKhabisSingleCard(): Result<ActionId> = onActor {
        gameCommandHandler.callHaftKhabisSingleCard()
    }

    suspend fun catchForgotHaftKhabisSingleCard(targetPlayerId: PlayerId): Result<ActionId> = onActor {
        gameCommandHandler.catchForgotHaftKhabisSingleCard(targetPlayerId)
    }

    suspend fun advanceHaftKhabisAfterRoundResults(): Result<ActionId> = onActor {
        gameCommandHandler.advanceHaftKhabisAfterRoundResults()
    }

    suspend fun exposeChaharBargRoubazCard(slotRef: DeckSlotRef): Result<ActionId> = onActor {
        gameCommandHandler.exposeChaharBargRoubazCard(slotRef)
    }

    suspend fun startKhafashiCountingRound(): Result<ActionId> = onActor {
        gameCommandHandler.startKhafashiCountingRound()
    }

    suspend fun drawYogiCard(): Result<ActionId> = onActor {
        gameCommandHandler.drawYogiCard()
    }

    suspend fun confirmYogiPoseAdopted(): Result<ActionId> = onActor {
        gameCommandHandler.confirmYogiPoseAdopted()
    }

    suspend fun forfeitYogiPose(): Result<ActionId> = onActor {
        gameCommandHandler.forfeitYogiPose()
    }

    suspend fun reportYogiViolation(targetPlayerId: PlayerId): Result<ActionId> = onActor {
        gameCommandHandler.reportYogiViolation(targetPlayerId)
    }

    suspend fun confirmYogiViolation(): Result<ActionId> = onActor {
        gameCommandHandler.confirmYogiViolation()
    }

    suspend fun dismissYogiViolation(): Result<ActionId> = onActor {
        gameCommandHandler.dismissYogiViolation()
    }

    suspend fun declareYogiSharedVictory(): Result<ActionId> = onActor {
        gameCommandHandler.declareYogiSharedVictory()
    }

    suspend fun assignPantomimePlayerToTeam(playerId: PlayerId, targetTeamId: String): Result<ActionId> = onActor {
        gameCommandHandler.assignPantomimePlayerToTeam(playerId, targetTeamId)
    }

    suspend fun changePantomimeTeamCount(teamCount: Int): Result<ActionId> = onActor {
        gameCommandHandler.changePantomimeTeamCount(teamCount)
    }

    suspend fun startPantomimeMatch(): Result<ActionId> = onActor {
        gameCommandHandler.startPantomimeMatch()
    }

    suspend fun selectPantomimeCategoryAndDifficulty(
        category: PantomimeCategory,
        difficulty: PantomimeDifficulty
    ): Result<ActionId> = onActor {
        gameCommandHandler.selectPantomimeCategoryAndDifficulty(category, difficulty)
    }

    suspend fun swapPantomimeWord(): Result<ActionId> = onActor {
        gameCommandHandler.swapPantomimeWord()
    }

    suspend fun startPantomimeActingTimer(): Result<ActionId> = onActor {
        gameCommandHandler.startPantomimeActingTimer()
    }

    suspend fun recordPantomimeFoul(reasonFa: String = "خطای اجرا"): Result<ActionId> = onActor {
        gameCommandHandler.recordPantomimeFoul(reasonFa)
    }

    suspend fun markPantomimeWordGuessed(): Result<ActionId> = onActor {
        gameCommandHandler.markPantomimeWordGuessed()
    }

    suspend fun skipPantomimeTurn(): Result<ActionId> = onActor {
        gameCommandHandler.skipPantomimeTurn()
    }

    suspend fun advancePantomimeNextTurn(): Result<ActionId> = onActor {
        gameCommandHandler.advancePantomimeNextTurn()
    }

    suspend fun rollSnakesAndLaddersDice(): Result<ActionId> = onActor {
        gameCommandHandler.rollSnakesAndLaddersDice()
    }

    suspend fun chooseSnakesAndLaddersSwapTarget(targetPlayerId: String?): Result<ActionId> = onActor {
        gameCommandHandler.chooseSnakesAndLaddersSwapTarget(targetPlayerId)
    }

    suspend fun useSherYadetNareHint(): Result<ActionId> = onActor {
        gameCommandHandler.useSherYadetNareHint(clock.nowMs())
    }

    suspend fun submitSherYadetNareChoice(optionIndex: Int): Result<ActionId> = onActor {
        gameCommandHandler.submitSherYadetNareChoice(optionIndex, clock.nowMs())
    }

    suspend fun judgeSherYadetNareRecite(outcome: ReciteJudgeOutcome): Result<ActionId> = onActor {
        gameCommandHandler.judgeSherYadetNareRecite(outcome, clock.nowMs())
    }

    suspend fun advanceSherYadetNareNextTurn(): Result<ActionId> = onActor {
        gameCommandHandler.advanceSherYadetNareNextTurn(clock.nowMs())
    }

    suspend fun rollTajerShahrDice(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.RollDice, "roll")
    }

    suspend fun buyTajerShahrProperty(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.BuyProperty, "buy")
    }

    suspend fun skipBuyTajerShahrProperty(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.SkipBuyProperty, "skip")
    }

    suspend fun startTajerShahrAuction(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.StartAuction, "aucstart")
    }

    suspend fun placeTajerShahrAuctionBid(amount: Int): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.PlaceAuctionBid(amount), "aucbid")
    }

    suspend fun passTajerShahrAuction(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.PassAuction, "aucpass")
    }

    suspend fun proposeTajerShahrTrade(
        targetPlayerId: String,
        offeredTileIds: List<Int>,
        requestedTileIds: List<Int>,
        offeredCash: Int,
        requestedCash: Int
    ): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(
            TajerShahrCommand.ProposeTrade(
                targetPlayerId = targetPlayerId,
                offeredTileIds = offeredTileIds,
                requestedTileIds = requestedTileIds,
                offeredCash = offeredCash,
                requestedCash = requestedCash
            ),
            "trprop"
        )
    }

    suspend fun acceptTajerShahrTrade(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.AcceptTrade, "tracc")
    }

    suspend fun rejectTajerShahrTrade(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.RejectTrade, "trrej")
    }

    suspend fun cancelTajerShahrTrade(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.CancelTrade, "trcan")
    }

    suspend fun buildTajerShahrHouse(tileIndex: Int): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.BuildHouse(tileIndex), "build")
    }

    suspend fun sellTajerShahrHouse(tileIndex: Int): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.SellHouse(tileIndex), "sell")
    }

    suspend fun mortgageTajerShahrProperty(tileIndex: Int): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.MortgageProperty(tileIndex), "mort")
    }

    suspend fun unmortgageTajerShahrProperty(tileIndex: Int): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.UnmortgageProperty(tileIndex), "unmort")
    }

    suspend fun payTajerShahrJailFine(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.PayJailFine, "jfine")
    }

    suspend fun useTajerShahrJailFreeCard(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.UseJailFreeCard, "jcard")
    }

    suspend fun payTajerShahrDebt(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.PayDebt, "pdebt")
    }

    suspend fun declareTajerShahrBankruptcy(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.DeclareBankruptcy, "bankr")
    }

    suspend fun endTajerShahrTurn(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTajerShahrCommand(TajerShahrCommand.EndTurn, "end")
    }

    suspend fun makeChessMove(
        from: Int,
        to: Int,
        promotion: ChessPieceType? = null
    ): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(ChessMatchState::class.java)
        val now = clock.nowMs()
        val elapsed = if (st != null && st.config.variant.hasClock && st.moveSequenceNumber > 0) {
            (now - st.lastClockUpdateMs).coerceIn(0L, 600_000L)
        } else 0L
        gameCommandHandler.dispatchChessCommand(
            ChessCommand.MakeMove(
                from = from,
                to = to,
                promotion = promotion,
                elapsedMs = elapsed,
                nowLogicalMs = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, now)
            ),
            "move"
        )
    }

    suspend fun resignChess(): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(ChessMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchChessCommand(ChessCommand.Resign(now), "resign")
    }

    suspend fun offerChessDraw(): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(ChessMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchChessCommand(ChessCommand.OfferDraw(now), "draw")
    }

    suspend fun acceptChessDraw(): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(ChessMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchChessCommand(ChessCommand.AcceptDraw(now), "adraw")
    }

    suspend fun declineChessDraw(): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(ChessMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchChessCommand(ChessCommand.DeclineDraw(now), "ddraw")
    }

    suspend fun submitBattleshipPlacement(ships: List<PlacedShip>): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(BattleshipMatchState::class.java)
            ?: return@onActor Result.failure(IllegalStateException("مسابقه فعال «نبرد دریایی» وجود ندارد."))
        val roomId = activeRoomId
            ?: return@onActor Result.failure(IllegalStateException("اتاق فعالی برای نبرد دریایی وجود ندارد."))
        val matchKey = activeMatchSecretKey()
            ?: return@onActor Result.failure(IllegalStateException("شناسه مسابقه نبرد دریایی در دسترس نیست."))
        val err = com.example.game.battleship.BattleshipRulesEngine.validateFleetPlacement(st.config, ships)
        if (err != null) {
            return@onActor Result.failure(IllegalArgumentException(err))
        }
        val salt = com.example.game.core.HiddenStateCommitHelper.generateSalt(securityRandom)
        val commitment = com.example.game.battleship.BattleshipRulesEngine.buildPlacementCommitment(
            roomId = roomId,
            matchId = st.matchId,
            playerId = localPlayerId,
            ships = ships,
            salt = salt
        )
        val fleetKey = "$matchKey:${localPlayerId.value}"
        val sortedShips = ships.sortedBy { it.id }
        localBattleshipFleets[fleetKey] = sortedShips to salt
        val now = maxOf(st.lastEventLogicalMs + 1L, clock.nowMs())
        val result = gameCommandHandler.dispatchBattleshipCommand(
            BattleshipCommand.CommitPlacement(commitment, now),
            "place"
        )
        if (result.isFailure) {
            localBattleshipFleets.remove(fleetKey)
        }
        result
    }

    suspend fun fireBattleshipShot(row: Int, col: Int): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(BattleshipMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchBattleshipCommand(BattleshipCommand.FireShot(row, col, now), "shot")
    }

    suspend fun fireBattleshipSalvo(targets: List<GridCell>): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(BattleshipMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchBattleshipCommand(BattleshipCommand.FireSalvo(targets, now), "salvo")
    }

    suspend fun useBattleshipSonar(centerRow: Int, centerCol: Int): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(BattleshipMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchBattleshipCommand(BattleshipCommand.UseSonar(centerRow, centerCol, now), "sonar")
    }

    suspend fun resignBattleship(): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(BattleshipMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchBattleshipCommand(BattleshipCommand.Resign(now), "resign")
    }

    suspend fun flickFootballShot(capIndex: Int, quantizedVx: Int, quantizedVy: Int): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(FootballMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchFootballCommand(
            FootballCommand.FlickShot(capIndex, quantizedVx, quantizedVy, now),
            "shot"
        )
    }

    suspend fun expireFootballClock(): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(FootballMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchFootballCommand(FootballCommand.ClockExpired(now), "clock")
    }

    suspend fun resignFootball(): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(FootballMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchFootballCommand(FootballCommand.Resign(now), "resign")
    }

    suspend fun playBluffClaim(cardIds: List<String>, claimedRank: PlayingRank): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(BluffMatchState::class.java)
            ?: return@onActor Result.failure(IllegalStateException("مسابقه فعال «بلوف» وجود ندارد."))
        val now = maxOf(st.lastEventLogicalMs + 1L, clock.nowMs())
        if (st.isSealedMode) {
            val roomId = activeRoomId
                ?: return@onActor Result.failure(IllegalStateException("اتاق فعالی برای بلوف وجود ندارد."))
            val matchCount = stateMachine?.roomState?.completedMatchCount ?: 0
            val entriesMap = getOrOpenLocalBluffEntriesOnActor(roomId, matchCount, st)
                ?: return@onActor Result.failure(IllegalStateException("دست رمزنگاری‌شده بلوف هنوز باز نشده است."))
            val ownedRefs = st.handSlotRefsByPlayer[localPlayerId].orEmpty().toMutableList()
            val selectedRefs = ArrayList<DeckSlotRef>(cardIds.size)
            for (code in cardIds) {
                val found = ownedRefs.firstOrNull { ref -> entriesMap[ref]?.cardCode == code }
                    ?: return@onActor Result.failure(IllegalArgumentException("کارت انتخاب‌شده در دست شما یافت نشد: $code"))
                selectedRefs += found
                ownedRefs.remove(found)
            }
            val batchSalt = com.example.game.core.HiddenStateCommitHelper.generateSalt(securityRandom)
            val batchCommitment = com.example.game.bluff.BluffDealGenerator.computeBatchCommitment(
                roomId = roomId,
                matchId = st.matchId,
                roundNumber = st.roundNumber,
                actorPlayerId = localPlayerId,
                slotRefs = selectedRefs,
                slotCommitments = st.slotCommitments,
                batchSalt = batchSalt
            )
            gameCommandHandler.dispatchBluffCommand(
                BluffCommand.PlaySealedClaim(selectedRefs, claimedRank, batchCommitment, now),
                "claim"
            )
        } else {
            gameCommandHandler.dispatchBluffCommand(BluffCommand.PlayClaim(cardIds, claimedRank, now), "claim")
        }
    }

    suspend fun callBluff(): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(BluffMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchBluffCommand(BluffCommand.CallBluff(now), "bluff")
    }

    suspend fun passBluffTurn(): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(BluffMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchBluffCommand(BluffCommand.PassTurn(now), "pass")
    }

    suspend fun acknowledgeBluffReveal(): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(BluffMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchBluffCommand(BluffCommand.AcknowledgeReveal(now), "ack")
    }

    suspend fun submitTriviaAnswer(questionIndex: Int, optionIndex: Int, elapsedMs: Long): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(TriviaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchTriviaCommand(TriviaCommand.SubmitAnswer(questionIndex, optionIndex, elapsedMs, now), "ans")
    }

    suspend fun useTriviaLifeline(lifeline: TriviaLifeline): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(TriviaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchTriviaCommand(TriviaCommand.UseLifeline(lifeline, now), "life")
    }

    suspend fun pickTriviaCategory(category: TriviaCategory): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(TriviaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchTriviaCommand(TriviaCommand.PickCategory(category, now), "cat")
    }

    suspend fun advanceTriviaRound(): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(TriviaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchTriviaCommand(TriviaCommand.AdvanceRound(now), "adv")
    }

    suspend fun timeoutTriviaRound(questionIndex: Int): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(TriviaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchTriviaCommand(TriviaCommand.TimeoutRound(questionIndex, now), "to")
    }

    suspend fun hideGolYaPooch(handIndex: Int): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(GolYaPoochMatchState::class.java)
            ?: return@onActor Result.failure(IllegalStateException("مسابقه فعال «گل یا پوچ» وجود ندارد."))
        val roomId = activeRoomId
            ?: return@onActor Result.failure(IllegalStateException("اتاق فعالی برای گل یا پوچ وجود ندارد."))
        val matchKey = activeMatchSecretKey()
            ?: return@onActor Result.failure(IllegalStateException("شناسه مسابقه گل یا پوچ در دسترس نیست."))
        val err = com.example.game.golyapooch.GolYaPoochRulesEngine.validateHide(st, localPlayerId, handIndex)
        if (err != null) {
            return@onActor Result.failure(IllegalArgumentException(err))
        }
        val salt = com.example.game.core.HiddenStateCommitHelper.generateSalt(securityRandom)
        val isShahGol = st.isShahGolSituation
        val commitment = com.example.game.golyapooch.GolYaPoochRulesEngine.buildGolCommitment(
            roomId = roomId,
            matchId = st.matchId,
            roundNumber = st.roundNumber,
            hiderPlayerId = st.hiderPlayerId,
            handIndex = handIndex,
            isShahGol = isShahGol,
            salt = salt
        )
        val roundKey = "$matchKey:r${st.roundNumber}"
        localGolYaPoochChoices[roundKey] = Triple(handIndex, isShahGol, salt)
        val now = maxOf(st.lastEventLogicalMs + 1L, clock.nowMs())
        val result = gameCommandHandler.dispatchGolYaPoochCommand(
            GolYaPoochCommand.CommitHideGol(commitment, now),
            "hide"
        )
        if (result.isFailure) {
            localGolYaPoochChoices.remove(roundKey)
        }
        result
    }

    suspend fun guessGolYaPooch(handIndex: Int, useTakZarb: Boolean): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(GolYaPoochMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchGolYaPoochCommand(GolYaPoochCommand.GuessGol(handIndex, useTakZarb, now), "guess")
    }

    suspend fun eliminatePoochGolYaPooch(handIndex: Int): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(GolYaPoochMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchGolYaPoochCommand(GolYaPoochCommand.EliminatePooch(handIndex, now), "pooch")
    }

    suspend fun nextRoundGolYaPooch(): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(GolYaPoochMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchGolYaPoochCommand(GolYaPoochCommand.NextRound(now), "next")
    }

    suspend fun drawDabernaTile(): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(DabernaMatchState::class.java)
            ?: return@onActor Result.failure(IllegalStateException("مسابقه فعال «دبرنا» وجود ندارد."))
        val now = maxOf(st.lastEventLogicalMs + 1L, clock.nowMs())
        if (st.isSealedPoolMode) {
            val matchKey = activeMatchSecretKey()
                ?: return@onActor Result.failure(IllegalStateException("شناسه مسابقه دبرنا در دسترس نیست."))
            val secret = dealerDabernaSecrets[matchKey]
                ?: return@onActor Result.failure(IllegalStateException("فقط پخش‌کننده می‌تواند مهره بعدی را از کیسه رمزنگاری‌شده بکشد."))
            val drawIdx = st.drawnNumbers.size
            val nextTile = secret.fullOrder.getOrNull(drawIdx)
                ?: return@onActor Result.failure(IllegalStateException("تمام مهره‌های کیسه خارج شده‌اند."))
            gameCommandHandler.dispatchDabernaCommand(
                DabernaCommand.DrawRevealedTile(drawIdx, nextTile, now),
                "draw"
            )
        } else {
            gameCommandHandler.dispatchDabernaCommand(DabernaCommand.DrawNextTile(now), "draw")
        }
    }

    suspend fun toggleDabernaAutoDraw(enabled: Boolean): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(DabernaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchDabernaCommand(DabernaCommand.ToggleAutoDraw(enabled, now), "auto")
    }

    suspend fun markDabernaCell(cardIndex: Int, row: Int, col: Int): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(DabernaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchDabernaCommand(DabernaCommand.MarkCell(cardIndex, row, col, now), "mark")
    }

    suspend fun claimDabernaPrize(prizeType: DabernaPrizeType): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(DabernaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchDabernaCommand(DabernaCommand.ClaimPrize(prizeType, now), "claim")
    }

    suspend fun takeKahrobaDifferentGems(gems: Set<KahrobaGem>): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(KahrobaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchKahrobaCommand(KahrobaCommand.TakeDifferentGems(gems, now), "take3")
    }

    suspend fun takeKahrobaTwoSameGem(gem: KahrobaGem): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(KahrobaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchKahrobaCommand(KahrobaCommand.TakeTwoSameGem(gem, now), "take2")
    }

    suspend fun reserveKahrobaBoardCard(tier: Int, slot: Int): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(KahrobaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchKahrobaCommand(KahrobaCommand.ReserveBoardCard(tier, slot, now), "resb")
    }

    suspend fun reserveKahrobaDeckTop(tier: Int): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(KahrobaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchKahrobaCommand(KahrobaCommand.ReserveDeckTop(tier, now), "resd")
    }

    suspend fun purchaseKahrobaBoardCard(tier: Int, slot: Int): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(KahrobaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchKahrobaCommand(KahrobaCommand.PurchaseBoardCard(tier, slot, now), "buyb")
    }

    suspend fun purchaseKahrobaReservedCard(cardId: Int): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(KahrobaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchKahrobaCommand(KahrobaCommand.PurchaseReservedCard(cardId, now), "buyr")
    }

    suspend fun discardKahrobaTokens(tokens: Map<KahrobaGem, Int>): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(KahrobaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchKahrobaCommand(KahrobaCommand.DiscardTokens(tokens, now), "disc")
    }

    suspend fun selectKahrobaNoble(nobleId: Int): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(KahrobaMatchState::class.java)
        val now = maxOf((st?.lastEventLogicalMs ?: 0L) + 1L, clock.nowMs())
        gameCommandHandler.dispatchKahrobaCommand(KahrobaCommand.SelectNoble(nobleId, now), "noble")
    }

    suspend fun passDastehJoorCard(outgoingSlotRef: DeckSlotRef): Result<ActionId> = onActor {
        val roomId = activeRoomId ?: return@onActor Result.failure(IllegalStateException("اتاق فعالی وجود ندارد."))
        val st = stateMachine?.activeGameStateAs(DastehJoorState::class.java)
            ?: return@onActor Result.failure(IllegalStateException("مسابقه فعال «دسته‌جور» وجود ندارد."))
        val sealed = if (st.isSealedMode) {
            val entry = dastehJoorDriver.localSecretEntryForRef(outgoingSlotRef)
                ?: return@onActor Result.failure(IllegalStateException("اطلاعات رمزنگاری کارت یافت نشد."))
            val recipient = DastehJoorStateMachine.nextClockwiseSeat(st.seatOrder, localPlayerId)
            val key = verifiedHpkePublicKeys[recipient]
                ?: return@onActor Result.failure(IllegalStateException("کلید عمومی همسایه هنوز تأیید نشده است."))
            DastehJoorDealer.sealCardTransfer(
                roomId = roomId,
                matchId = st.matchId,
                roundIndex = st.roundIndex,
                passSeq = st.passSeq + 1,
                recipientPlayerId = recipient,
                entry = entry,
                recipientHpkeKey = key,
                sealerHook = hpkeSealerHook
            ).getOrElse { return@onActor Result.failure(it) }
        } else {
            ByteArray(0)
        }
        gameCommandHandler.dispatchDastehJoorPass(outgoingSlotRef, sealed)
    }

    suspend fun claimDastehJoorHand(isBluffDeclaration: Boolean): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(DastehJoorState::class.java)
            ?: return@onActor Result.failure(IllegalStateException("مسابقه فعال «دسته‌جور» وجود ندارد."))
        val refs = st.handSlotRefsByPlayer[localPlayerId].orEmpty()
        val revealed = if (st.isSealedMode) {
            dastehJoorDriver.localSecretEntriesForRefs(refs)
                ?: return@onActor Result.failure(IllegalStateException("اطلاعات رمزنگاری دست کامل نیست."))
        } else {
            emptyList()
        }
        gameCommandHandler.dispatchDastehJoorClaim(revealed, isBluffDeclaration)
    }

    suspend fun slapDastehJoorHand(
        raceEpoch: Int,
        localReactionMs: Long,
        clientClaimedAtMs: Long
    ): Result<ActionId> = onActor {
        gameCommandHandler.dispatchDastehJoorSlap(raceEpoch, localReactionMs, clientClaimedAtMs)
    }

    suspend fun selectTakhtehGachiWord(choiceIndex: Int): Result<ActionId> = onActor {
        val roomId = activeRoomId ?: return@onActor Result.failure(IllegalStateException("اتاق فعالی وجود ندارد."))
        val st = stateMachine?.activeGameStateAs(TakhtehGachiState::class.java)
            ?: return@onActor Result.failure(IllegalStateException("مسابقه فعال «تخته گچی» وجود ندارد."))
        val chosenWord = takhtehGachiDriver.localChoices().getOrNull(choiceIndex)
            ?: return@onActor Result.failure(IllegalStateException("واژه انتخابی هنوز بازگشایی نشده است."))
        val drawerKey = verifiedHpkePublicKeys[localPlayerId]
            ?: return@onActor Result.failure(IllegalStateException("کلید HPKE نقاش آماده نیست."))
        val salt = takhtehGachiDriver.dealerWordForChoice(st.matchId, st.turnNumber, choiceIndex)?.second
        val pkg = TakhtehGachiWordSealer.sealActiveWordForDrawer(
            roomId = roomId,
            matchId = st.matchId,
            turnNumber = st.turnNumber,
            swapIndex = 0,
            drawerPlayerId = localPlayerId,
            drawerHpkeKey = drawerKey,
            word = chosenWord,
            saltOverride = salt,
            sealerHook = hpkeSealerHook,
            random = securityRandom
        ).getOrElse { return@onActor Result.failure(it) }
        if (st.dealerPlayerId == localPlayerId) {
            takhtehGachiDriver.onDealerSelectedWord(st.matchId, st.turnNumber, pkg.word)
        }
        gameCommandHandler.dispatchTakhtehGachiSelectWord(
            choiceIndex = choiceIndex,
            difficulty = pkg.word.difficulty,
            category = pkg.word.category,
            sealedActiveWordForDrawer = pkg.sealedWordCiphertext,
            activeWordCommitmentHash = pkg.wordCommitmentHash,
            normalizedLength = pkg.normalizedLength,
            spaceIndices = pkg.spaceIndices,
            wordCount = pkg.wordCount
        )
    }

    suspend fun swapTakhtehGachiWord(): Result<ActionId> = onActor {
        val roomId = activeRoomId ?: return@onActor Result.failure(IllegalStateException("اتاق فعالی وجود ندارد."))
        val st = stateMachine?.activeGameStateAs(TakhtehGachiState::class.java)
            ?: return@onActor Result.failure(IllegalStateException("مسابقه فعال «تخته گچی» وجود ندارد."))
        val drawerKey = verifiedHpkePublicKeys[st.drawerPlayerId]
            ?: return@onActor Result.failure(IllegalStateException("کلید HPKE نقاش آماده نیست."))
        val seed = TakhtehGachiWordBank.deterministicSeedLong(roomId.value, st.matchId, "swap", "t${st.turnNumber}")
        val replacement = TakhtehGachiWordBank.drawReplacementWord(
            config = st.config,
            preferredDifficulty = st.activeDifficulty ?: com.example.game.takhtehgachi.TakhtehGachiDifficulty.MEDIUM,
            usedWordIds = st.usedWordIds,
            seed = seed
        )
        val pkg = TakhtehGachiWordSealer.sealActiveWordForDrawer(
            roomId = roomId,
            matchId = st.matchId,
            turnNumber = st.turnNumber,
            swapIndex = st.swapCount + 1,
            drawerPlayerId = st.drawerPlayerId,
            drawerHpkeKey = drawerKey,
            word = replacement,
            sealerHook = hpkeSealerHook,
            random = securityRandom
        ).getOrElse { return@onActor Result.failure(it) }
        if (st.dealerPlayerId == localPlayerId) {
            takhtehGachiDriver.onDealerSelectedWord(st.matchId, st.turnNumber, pkg.word)
        }
        gameCommandHandler.dispatchTakhtehGachiSwapWord(
            newDifficulty = pkg.word.difficulty,
            newCategory = pkg.word.category,
            newSealedActiveWordForDrawer = pkg.sealedWordCiphertext,
            newWordCommitmentHash = pkg.wordCommitmentHash,
            newNormalizedLength = pkg.normalizedLength,
            newSpaceIndices = pkg.spaceIndices,
            newWordCount = pkg.wordCount
        )
    }

    suspend fun broadcastTakhtehGachiLiveStroke(
        colorIndex: Int,
        widthIndex: Int,
        isEraser: Boolean,
        points: List<com.example.game.takhtehgachi.ChalkPoint>,
        isStrokeEnd: Boolean
    ) = onActor {
        val st = stateMachine?.activeGameStateAs(TakhtehGachiState::class.java) ?: return@onActor
        if (st.phase != com.example.game.takhtehgachi.TakhtehGachiPhase.DRAWING || st.drawerPlayerId != localPlayerId) {
            return@onActor
        }
        val payload = TakhtehGachiStrokeCodec.encodeLiveDeltaPoints(
            colorIndex = colorIndex,
            widthIndex = widthIndex,
            isEraser = isEraser,
            points = points,
            isStrokeEnd = isStrokeEnd
        )
        val delta = EncryptedSessionMessage.LiveCanvasDelta(
            matchId = st.matchId,
            turnNumber = st.turnNumber,
            senderPlayerId = localPlayerId,
            payloadBytes = payload
        )
        for (peerId in securityManager.verifiedPeerConnections().keys) {
            if (peerId != localPeerId) sendEncryptedToPeer(peerId, delta)
        }
    }

    suspend fun commitTakhtehGachiStrokeBatch(strokes: List<ChalkStroke>): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTakhtehGachiStrokeBatch(strokes)
    }

    suspend fun undoTakhtehGachiStroke(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTakhtehGachiUndo()
    }

    suspend fun clearTakhtehGachiBoard(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTakhtehGachiClear()
    }

    suspend fun submitTakhtehGachiGuess(rawGuess: String): Result<Unit> = onActor {
        val st = stateMachine?.activeGameStateAs(TakhtehGachiState::class.java)
            ?: return@onActor Result.failure(IllegalStateException("مسابقه فعال «تخته گچی» وجود ندارد."))
        val dealerId = st.dealerPlayerId
            ?: return@onActor Result.failure(IllegalStateException("پخش‌کننده فعال یافت نشد."))
        if (dealerId == localPlayerId) {
            takhtehGachiDriver.handlePrivateGuessAsDealer(
                state = st,
                dealerPlayerId = localPlayerId,
                guesserPlayerId = localPlayerId,
                turnNumber = st.turnNumber,
                rawGuess = rawGuess,
                nowMs = clock.nowMs(),
                enqueueCommand = ::enqueueCommandOnActor,
                sendPrivateCloseHint = { target, _, _ ->
                    if (target == localPlayerId) takhtehGachiDriver.onPrivateCloseHintReceived()
                }
            )
            publishSnapshot()
            return@onActor Result.success(Unit)
        }
        val dealerPeerId = PeerId(dealerId.value)
        val msg = EncryptedSessionMessage.TakhtehGachiPrivateMessage(
            matchId = st.matchId,
            turnNumber = st.turnNumber,
            senderPlayerId = localPlayerId,
            subKind = EncryptedSessionMessage.TakhtehGachiPrivateMessage.SUBKIND_GUESS_SUBMIT,
            text = rawGuess.trim().take(48)
        )
        sendEncryptedToPeer(dealerPeerId, msg)
        Result.success(Unit)
    }

    suspend fun castTakhtehGachiCheatVote(): Result<ActionId> = onActor {
        gameCommandHandler.dispatchTakhtehGachiCheatVote()
    }

    suspend fun markTakhtehGachiTeamResult(
        isCorrect: Boolean,
        isCheatAnnul: Boolean = false
    ): Result<ActionId> = onActor {
        val revealed = if (!isCorrect || isCheatAnnul) {
            val st = stateMachine?.activeGameStateAs(TakhtehGachiState::class.java)
            st?.let { takhtehGachiDriver.dealerActiveWord(it.matchId, it.turnNumber)?.textFa }.orEmpty()
        } else {
            ""
        }
        gameCommandHandler.dispatchTakhtehGachiMarkTeamResult(isCorrect, isCheatAnnul, revealed)
    }

    suspend fun submitTakhtehGachiStealGuess(isCorrect: Boolean): Result<ActionId> = onActor {
        val st = stateMachine?.activeGameStateAs(TakhtehGachiState::class.java)
        val revealed = st?.let { takhtehGachiDriver.dealerActiveWord(it.matchId, it.turnNumber)?.textFa }.orEmpty()
        gameCommandHandler.dispatchTakhtehGachiStealGuess(isCorrect, revealed)
    }

    suspend fun completeKhafashiCountStep(expectedStep: Int): Result<ActionId> = onActor {
        gameCommandHandler.completeKhafashiCountStep(expectedStep)
    }

    suspend fun reportKhafashiMistake(accusedPlayerId: PlayerId? = null): Result<ActionId> = onActor {
        gameCommandHandler.reportKhafashiMistake(accusedPlayerId)
    }

    suspend fun confirmKhafashiMistake(): Result<ActionId> = onActor {
        gameCommandHandler.confirmKhafashiMistake()
    }

    suspend fun dismissKhafashiMistake(): Result<ActionId> = onActor {
        gameCommandHandler.dismissKhafashiMistake()
    }

    suspend fun acknowledgeKhafashiNewRule(): Result<ActionId> = onActor {
        gameCommandHandler.acknowledgeKhafashiNewRule()
    }

    suspend fun playChaharBargCard(
        slotRef: DeckSlotRef,
        capturedTableSlotRefs: List<DeckSlotRef> = emptyList()
    ): Result<ActionId> = onActor {
        gameCommandHandler.playChaharBargCard(slotRef, capturedTableSlotRefs)
    }

    suspend fun advanceChaharBargAfterHandResults(): Result<ActionId> = onActor {
        gameCommandHandler.advanceChaharBargAfterHandResults()
    }

    suspend fun selectHokmTrump(trumpSuit: PlayingSuit): Result<ActionId> = onActor {
        gameCommandHandler.selectHokmTrump(trumpSuit)
    }

    suspend fun playHokmCard(slotRef: DeckSlotRef): Result<ActionId> = onActor {
        gameCommandHandler.playHokmCard(slotRef)
    }

    suspend fun advanceHokmAfterHandResults(): Result<ActionId> = onActor {
        gameCommandHandler.advanceHokmAfterHandResults()
    }

    suspend fun updateLocalDraft(category: String, value: String): Boolean = onActor {
        gameCommandHandler.updateLocalDraft(category, value)
    }

    suspend fun pressStop(): Result<ActionId> = onActor {
        gameCommandHandler.pressStop()
    }

    suspend fun submitWordScore(
        targetPlayerId: PlayerId,
        category: String,
        score: Int
    ): Result<ActionId> = onActor {
        gameCommandHandler.submitWordScore(targetPlayerId, category, score)
    }

    suspend fun approveScores(): Result<ActionId> = onActor {
        gameCommandHandler.approveScores()
    }

    suspend fun advanceAfterRoundResults(): Result<ActionId> = onActor {
        gameCommandHandler.advanceAfterRoundResults()
    }

    suspend fun castEarlyTerminationVote(
        voteId: String,
        approve: Boolean,
        proposeIfNone: Boolean = false
    ): Result<ActionId> = onActor {
        val nowMs = clock.nowMs()
        val room = stateMachine?.roomState
        val command = if (proposeIfNone && room?.activeVote == null) {
            RoomGovernanceCommand.ProposeEarlyTermination(
                proposerPlayerId = localPlayerId,
                voteId = voteId,
                nowLogicalMs = nowMs
            )
        } else {
            RoomGovernanceCommand.CastEarlyTerminationVote(
                voterPlayerId = localPlayerId,
                voteId = voteId,
                approve = approve,
                nowLogicalMs = nowMs
            )
        }
        val actionId = nextActionId("early-term")
        enqueueCommandOnActor(actionId, RoomGovernanceCodec.encodeToEnvelope(command))
        publishSnapshot()
        Result.success(actionId)
    }

    suspend fun proposeNextGameVote(
        voteId: String,
        candidateGameIds: List<String>
    ): Result<ActionId> = onActor {
        val command = RoomGovernanceCommand.ProposeNextGameVote(
            proposerId = localPlayerId,
            voteId = voteId,
            candidateGameIds = candidateGameIds,
            nowLogicalMs = clock.nowMs()
        )
        val actionId = nextActionId("next-game-prop")
        enqueueCommandOnActor(actionId, RoomGovernanceCodec.encodeToEnvelope(command))
        publishSnapshot()
        Result.success(actionId)
    }

    suspend fun castNextGameVote(
        voteId: String,
        selectedGameId: String
    ): Result<ActionId> = onActor {
        val command = RoomGovernanceCommand.CastNextGameVote(
            voterId = localPlayerId,
            voteId = voteId,
            selectedGameId = selectedGameId,
            nowLogicalMs = clock.nowMs()
        )
        val actionId = nextActionId("next-game-cast")
        enqueueCommandOnActor(actionId, RoomGovernanceCodec.encodeToEnvelope(command))
        publishSnapshot()
        Result.success(actionId)
    }

    suspend fun resolveNextGameVote(
        voteId: String
    ): Result<ActionId> = onActor {
        val command = RoomGovernanceCommand.ResolveNextGameVote(
            voteId = voteId,
            nowLogicalMs = clock.nowMs()
        )
        val actionId = nextActionId("next-game-res")
        enqueueCommandOnActor(actionId, RoomGovernanceCodec.encodeToEnvelope(command))
        publishSnapshot()
        Result.success(actionId)
    }

    /**
     * خروج باوقار از اتاق:
     * اگر گره فعلی رهبر فنی Raft باشد، فرمان `LeaveRoom` و انتقال رهبری (§3.10) را اجرا کرده و تا
     * تحویل رهبری به یکی از رأی‌دهندگان باقی‌مانده منتظر می‌ماند، سپس اتصال‌ها را تمیز می‌بندد.
     */
    suspend fun leaveRoomGracefully(transferWaitTimeoutMs: Long = 2_500L): Result<Unit> {
        if (isShutDown.get()) return Result.success(Unit)
        val waitForTransfer = try {
            onActor {
                if (isShutDown.get()) return@onActor false
                phase = LiveSessionPhase.LEAVING
                cancelAllReconnectJobs()
                val coord = coordinator
                val node = raftNode
                if (coord != null && node != null) {
                    val leaveActionId = ActionId("leave-${activeRoomId?.value}-${localPlayerId.value}")
                    if (node.role == RaftRole.LEADER && node.clusterConfig.voters.size > 1) {
                        coord.governance.initiateGracefulLeave(
                            leaveActionId = leaveActionId,
                            leavingPlayerId = localPlayerId,
                            leavingNodeId = localNodeId,
                            originPeerId = localPeerId.value
                        )
                        publishSnapshot()
                        return@onActor true
                    } else {
                        enqueueCommandOnActor(
                            leaveActionId,
                            RoomGovernanceCodec.encodeToEnvelope(RoomGovernanceCommand.LeaveRoom(localPlayerId))
                        )
                        publishSnapshot()
                        return@onActor false
                    }
                }
                false
            }
        } catch (ce: CancellationException) {
            if (isShutDown.get() && currentCoroutineContext().isActive) {
                shutdown()
                return Result.success(Unit)
            }
            throw ce
        }

        val deadline = clock.nowMs() + transferWaitTimeoutMs
        while (clock.nowMs() < deadline && !isShutDown.get()) {
            val done = try {
                onActor {
                    val node = raftNode
                    val leftCommitted = stateMachine?.roomState?.participants?.get(localPlayerId)?.status ==
                        com.example.governance.ParticipantStatus.LEFT
                    if (waitForTransfer) {
                        node == null || (node.role != RaftRole.LEADER && (leftCommitted || node.leaderId != localNodeId))
                    } else {
                        node == null || leftCommitted || (node.role != RaftRole.LEADER && node.leaderId == null)
                    }
                }
            } catch (ce: CancellationException) {
                if (isShutDown.get() && currentCoroutineContext().isActive) break
                throw ce
            }
            if (done) break
            delay(30L)
        }

        shutdown()
        return Result.success(Unit)
    }

    suspend fun shutdown() {
        if (!isShutDown.compareAndSet(false, true)) return
        runCatching {
            onActorForShutdown {
                phase = LiveSessionPhase.SHUTDOWN
                cancelAllReconnectJobs()
                tickLoopJob?.cancel()
                tickLoopJob = null
                eventCollectorJob?.cancel()
                eventCollectorJob = null
                localDraftController.clearDraft()
                socialManager.clear()
                botCoordinator.clearAll()
                isSoloAiSession = false
                dotsAndBoxesDriver.reset()
        chessDriver.reset()
        battleshipDriver.reset()
        footballDriver.reset()
        bluffDriver.reset()
        triviaDriver.reset()
        golYaPoochDriver.reset()
        dabernaDriver.reset()
        kahrobaDriver.reset()
        dastehJoorDriver.reset()
        takhtehGachiDriver.reset()
                menschDriver.reset()
                clearBatch3LocalSecrets()
                seenSocialEventIds.clear()
                spyDriver.clearSecrets()
                spyDriver.reset()
                mafiaDriver.clearSecrets()
                mafiaDriver.reset()
                codenamesDriver.clearSecrets()
                codenamesDriver.reset()
                unoDriver.clearSecrets()
                unoDriver.reset()
                haftKhabisDriver.clearSecrets()
                haftKhabisDriver.reset()
                chaharBargDriver.clearSecrets()
                chaharBargDriver.reset()
                hokmDriver.clearSecrets()
                hokmDriver.reset()
                timerCoordinator.reset()
                pendingForwards.clear()
                pendingAdmissions.clear()
                disconnectedSinceMs.clear()
                disconnectProposedForPeer.clear()
                lastKeepAliveReplyMs.clear()
                securityManager.closeAllAndZeroize()
                publishSnapshot()
            }
        }
        runCatching { transport.shutdown() }
        actorScope.cancel()
        actorExecutor.shutdownNow()
    }

    /**
     * صرفاً جهت مشاهده دقیق وضعیت داخلی Raft و امنیت در آزمون‌های یکپارچه loopback.
     */
    suspend fun raftNodeSnapshotForTesting(): Pair<RaftRole?, RaftClusterConfig?> = onActor {
        raftNode?.role to raftNode?.clusterConfig
    }

    suspend fun activeConnectionIdForPeerForTesting(peerId: PeerId): TransportConnectionId? = onActor {
        securityManager.connectionForPeer(peerId)
    }

    suspend fun verifiedHpkePublicKeysForTesting(): Map<PlayerId, HpkePublicKey> = onActor {
        verifiedHpkePublicKeys.toMap()
    }

    suspend fun localHpkeKeyPairForTesting(): PrivatePayloadSealer.HpkeRecipientKeyPair = onActor {
        localHpkeKeyPair
    }

    // -------------------------------------------------------------------------
    // Internal Actor Execution
    // -------------------------------------------------------------------------

    private suspend fun joinEndpointInternal(
        roomId: RoomId,
        endpointAddress: PeerEndpointAddress,
        displayName: String,
        avatarToken: String = ""
    ): Result<TransportConnectionId> = onActor {
        check(!isShutDown.get()) { "LiveSessionRuntimeController is shut down" }
        phase = LiveSessionPhase.CONNECTING
        activeRoomId = roomId
        localDisplayName = displayName.trim().ifEmpty { "بازیکن" }
        localAvatarToken = avatarToken.trim()
        if (localAvatarToken.isNotEmpty()) {
            peerAvatarTokens[localPlayerId] = localAvatarToken
        }
        joiningAsGuest = true
        joinRequestActionId = ActionId("join-${roomId.value}-${localPlayerId.value}")
        joinTargetAddress = endpointAddress
        securityManager.setActiveRoom(roomId)

        // شروع سرور محلی روی پورت پویا تا سایر اعضای اتاق بتوانند مش کامل (Full Mesh) بسازند.
        if (transport.kind != TransportKind.ONLINE_RELAY && listeningEndpoint == null) {
            transport.startServer(null).onSuccess { ep ->
                listeningEndpoint = ep
            }
        }
        startTickLoopIfNeeded()
        val connResult = transport.connect(endpointAddress)
        if (connResult.isFailure) {
            phase = LiveSessionPhase.IDLE
            lastErrorFa = "اتصال به اتاق ناموفق بود: ${connResult.exceptionOrNull()?.message}"
        }
        publishSnapshot()
        connResult
    }

    private suspend fun submitGovernanceCommand(
        prefix: String,
        command: RoomGovernanceCommand
    ): Result<ActionId> = onActor {
        val actionId = nextActionId(prefix)
        enqueueCommandOnActor(actionId, RoomGovernanceCodec.encodeToEnvelope(command))
        publishSnapshot()
        Result.success(actionId)
    }

    private fun enqueueCommandOnActor(actionId: ActionId, envelope: VersionedPayloadEnvelope) {
        val node = raftNode
        if (node != null && node.role == RaftRole.LEADER) {
            when (node.proposeCommand(actionId, envelope, originPeerId = localPeerId.value)) {
                is ProposalResult.Accepted,
                is ProposalResult.DuplicateActionId -> return
                is ProposalResult.NotLeader,
                ProposalResult.NotVotingMember,
                is ProposalResult.LeadershipTransferInProgress -> {
                    pendingForwards[actionId] = PendingOutboundForward(actionId, envelope)
                }
            }
        } else {
            pendingForwards[actionId] = PendingOutboundForward(actionId, envelope)
            flushPendingForwardsOnActor()
        }
    }

    private fun initializeRaftAndStateMachine(
        roomId: RoomId,
        initialClusterConfig: RaftClusterConfig
    ) {
        val sm = RoomAndGameStateMachine(gameRegistry = gameRegistry)
        val storage = storageFactory(roomId)
        val executor = IdempotentActionExecutor(
            delegate = sm,
            durableStorage = storage
        )
        val seed = (localPeerId.value.hashCode().toLong() shl 32) xor
            (roomId.value.hashCode().toLong() and 0xFFFF_FFFFL)
        val node = RaftNode(
            nodeId = localNodeId,
            clusterConfig = initialClusterConfig,
            storage = storage,
            transport = encryptedRaftTransport,
            clock = clock,
            random = SeededRaftRandom(seed),
            timingConfig = timingConfig,
            stateMachine = executor
        )
        stateMachine = sm
        raftNode = node
        coordinator = RoomGameCoordinator(raftNode = node, compositeStateMachine = sm)
    }

    private fun startTickLoopIfNeeded() {
        if (tickLoopJob != null) return
        tickLoopJob = actorScope.launch {
            while (isActive && !isShutDown.get()) {
                delay(tickIntervalMs)
                onPeriodicTickActor()
            }
        }
    }

    private fun onPeriodicTickActor() {
        if (isShutDown.get()) return
        val node = raftNode
        if (node != null) {
            node.tick()
            drivePendingCreateRoomOnActor(node)
            drivePendingAdmissionsOnActor(node)
            drivePeerLivenessOnActor(node)
            driveBotLobbyAndGovernanceOnActor(node)
            driveLogicalTimeoutsOnActor(node)
            syncDraftLifecycleWithEsmFamilOnActor()
            driveSpyLifecycleOnActor(node)
            driveMafiaLifecycleOnActor(node)
            driveCodenamesLifecycleOnActor(node)
            driveUnoLifecycleOnActor(node)
            driveHaftKhabisLifecycleOnActor(node)
            driveDotsAndBoxesLifecycleOnActor(node)
            driveChessLifecycleOnActor(node)
            driveBattleshipHumanCommitRevealOnActor(node)
            driveBattleshipLifecycleOnActor(node)
            driveFootballLifecycleOnActor(node)
            driveBluffHumanAndDealerOnActor(node)
            driveBluffLifecycleOnActor(node)
            driveTriviaDealerOnActor(node)
            driveTriviaLifecycleOnActor(node)
            driveSherYadetNareDealerOnActor(node)
            driveGolYaPoochHumanCommitRevealOnActor(node)
            driveGolYaPoochLifecycleOnActor(node)
            driveDabernaDealerOnActor(node)
            driveDabernaLifecycleOnActor(node)
            driveKhafashiDealerOnActor(node)
            driveSnakesAndLaddersDealerOnActor(node)
            driveKahrobaDealerOnActor(node)
            driveKahrobaLifecycleOnActor(node)
            driveDastehJoorLifecycleOnActor(node)
            driveTakhtehGachiLifecycleOnActor(node)
            driveChaharBargLifecycleOnActor(node)
            driveHokmLifecycleOnActor(node)
            driveMenschLifecycleOnActor(node)
            flushPendingForwardsOnActor()
            maybeGossipPeerDirectoryOnActor(node)
        }
        maybeResendJoinClusterRequestOnActor()
        val tickNowMs = clock.nowMs()
        socialManager.pruneExpired(tickNowMs)
        if (lastErrorFa != null && lastErrorIsTransientSecurity && (tickNowMs - lastErrorSetAtMs) >= 4_500L) {
            lastErrorFa = null
            lastErrorIsTransientSecurity = false
        }
        emitMonotonicClockIfDue(tickNowMs)
        publishSnapshotIfStateChanged(tickNowMs)
    }

    private suspend fun handleTransportEventOnActor(event: TransportEvent) {
        if (isShutDown.get()) return
        when (event) {
            is TransportEvent.Listening -> {
                listeningEndpoint = event.endpoint
            }
            is TransportEvent.RoomDiscovered -> {
                discoveredRoomsMap[event.room.roomId] = event.room
            }
            is TransportEvent.RoomLost -> {
                discoveredRoomsMap.remove(event.roomId)
            }
            is TransportEvent.ConnectionOpened -> {
                securityManager.registerConnectionAddress(event.connectionId, event.remoteAddress)
                if (!event.isInbound) {
                    val outcomes = securityManager.initiateOutboundHandshake(event.connectionId, event.remoteAddress)
                    processSecurityOutcomesOnActor(outcomes)
                }
            }
            is TransportEvent.FrameReceived -> {
                val outcomes = securityManager.onInboundWireFrame(event.connectionId, event.frameBytes)
                processSecurityOutcomesOnActor(outcomes)
            }
            is TransportEvent.ConnectionClosed -> {
                val connectingPeer = connectingPeerByConn.remove(event.connectionId)
                if (connectingPeer != null) {
                    connectingPeerIds.remove(connectingPeer)
                }
                val closedPeerId = securityManager.onConnectionClosed(event.connectionId)
                lastKeepAliveReplyMs.remove(event.connectionId)
                if (closedPeerId != null) {
                    connectingPeerIds.remove(closedPeerId)
                    helloReceivedFromPeers.remove(closedPeerId)
                    disconnectedSinceMs.putIfAbsent(closedPeerId, clock.nowMs())
                    if (phase == LiveSessionPhase.ACTIVE || phase == LiveSessionPhase.CONNECTING) {
                        scheduleReconnectIfApplicableOnActor(closedPeerId)
                    }
                }
            }
            is TransportEvent.TransportError -> {
                lastErrorFa = event.message
            }
        }
        publishSnapshot()
    }

    private suspend fun processSecurityOutcomesOnActor(outcomes: List<SecurityInboundOutcome>) {
        for (outcome in outcomes) {
            when (outcome) {
                is SecurityInboundOutcome.SendWirePacket -> {
                    transport.sendFrame(outcome.connectionId, outcome.wireBytes)
                }
                is SecurityInboundOutcome.AwaitingSasConfirmation -> {
                    // Published via uiState.pendingSasVerifications
                }
                is SecurityInboundOutcome.PeerChannelVerified -> {
                    onPeerChannelVerifiedOnActor(outcome.peerId, outcome.wasAutoReconnectForPinnedKey)
                }
                is SecurityInboundOutcome.DecryptedSessionMessage -> {
                    onDecryptedSessionMessageOnActor(outcome.senderPeerId, outcome.message)
                }
                is SecurityInboundOutcome.KeepAliveReceived -> {
                    val now = clock.nowMs()
                    val last = lastKeepAliveReplyMs[outcome.connectionId] ?: 0L
                    if (last == 0L || now - last >= 1_000L) {
                        lastKeepAliveReplyMs[outcome.connectionId] = now
                        val pong = com.example.transport.TransportWirePacketCodec.encode(
                            com.example.transport.TransportWirePacket.KeepAlive
                        )
                        transport.sendFrame(outcome.connectionId, pong)
                    }
                }
                is SecurityInboundOutcome.SecurityRejected -> {
                    val isKeyMismatch =
                        outcome.reason == com.example.security.SecurityRejectionReason.PEER_KEY_MISMATCH
                    lastErrorFa = securityRejectionReasonToFa(outcome.reason)
                    lastErrorIsTransientSecurity = !isKeyMismatch &&
                        outcome.reason != com.example.security.SecurityRejectionReason.PEER_REJECTED
                    lastErrorSetAtMs = clock.nowMs()
                    if (isKeyMismatch || outcome.reason == com.example.security.SecurityRejectionReason.PEER_REJECTED) {
                        lastSecurityAlert = SecurityAlertInfo(
                            peerId = securityManager.peerIdForConnection(outcome.connectionId),
                            reason = outcome.reason,
                            isKeyMismatch = isKeyMismatch,
                            titleFa = if (isKeyMismatch) {
                                "هشدار امنیتی: تغییر کلید دستگاه (KEY_MISMATCH)"
                            } else {
                                "اتصال امنیتی رد شد"
                            },
                            messageFa = if (isKeyMismatch) {
                                "کلید رمزنگاری این دستگاه با کلید ثبت‌شده قبلی مطابقت ندارد. برای جلوگیری از حمله شنود یا جعل هویت، اتصال به‌صورت خودکار مسدود شد."
                            } else {
                                "کد امنیتی ۶ رقمی تأیید نشد و اتصال این دستگاه به اتاق مسدود شد."
                            },
                            occurredAtMs = clock.nowMs()
                        )
                    }
                    if (outcome.shouldCloseConnection) {
                        transport.closeConnection(outcome.connectionId, "SECURITY_${outcome.reason.name}")
                    }
                }
                is SecurityInboundOutcome.CloseSupersededConnection -> {
                    transport.closeConnection(outcome.connectionId, outcome.reason)
                }
            }
        }
    }

    private fun sendPeerHelloOnActor(peerId: PeerId) {
        val roomIdForBinding = activeRoomId ?: return
        val ep = listeningEndpoint
        val bindingSig = HpkeKeyBindingAuth.signBinding(
            identityHandle = localIdentityHandle,
            roomId = roomIdForBinding,
            hpkePublicKey = localHpkePublicKey
        )
        sendEncryptedToPeer(
            peerId,
            EncryptedSessionMessage.PeerHelloMetadata(
                peerId = localPeerId,
                displayName = localDisplayName,
                listeningHost = ep?.advertisedHost ?: "127.0.0.1",
                listeningPort = ep?.port ?: 0,
                hpkePublicKeysetBytes = localHpkePublicKey.keysetBytes,
                hpkeKeyBindingSignature = bindingSig,
                avatarToken = localAvatarToken
            )
        )
    }

    private fun securityRejectionReasonToFa(reason: com.example.security.SecurityRejectionReason): String =
        when (reason) {
            com.example.security.SecurityRejectionReason.PEER_KEY_MISMATCH ->
                "هشدار امنیتی: کلید هویتی دستگاه همتا تغییر کرده و اتصال مسدود شد."
            com.example.security.SecurityRejectionReason.PEER_UNVERIFIED ->
                "اتصال همتا هنوز تأیید امنیتی نشده است؛ در حال همگام‌سازی..."
            com.example.security.SecurityRejectionReason.PEER_REJECTED ->
                "تأیید امنیتی توسط همتا رد شد و اتصال بسته شد."
            com.example.security.SecurityRejectionReason.PEER_IDENTITY_MISMATCH ->
                "شناسه هویتی همتا با کلید امنیتی مطابقت ندارد."
            com.example.security.SecurityRejectionReason.ROOM_OR_SESSION_MISMATCH ->
                "بسته دریافتی مربوط به این اتاق یا نشست نیست."
            com.example.security.SecurityRejectionReason.HANDSHAKE_TIMED_OUT ->
                "زمان برقراری اتصال امن به پایان رسید؛ تلاش مجدد..."
            com.example.security.SecurityRejectionReason.HANDSHAKE_INVALID_STATE ->
                "وضعیت دست‌دادن امن نامعتبر بود؛ اتصال مجدد انجام می‌شود."
            com.example.security.SecurityRejectionReason.REPLAY_DETECTED,
            com.example.security.SecurityRejectionReason.STALE_SEQUENCE_OUTSIDE_WINDOW ->
                "بسته تکراری یا قدیمی در کانال امن نادیده گرفته شد."
            com.example.security.SecurityRejectionReason.AUTHENTICATION_TAG_FAILED ->
                "اصالت بسته رمزنگاری‌شده تأیید نشد و رد گردید."
            com.example.security.SecurityRejectionReason.INVALID_SIGNATURE,
            com.example.security.SecurityRejectionReason.INVALID_EPHEMERAL_KEY ->
                "امضای امنیتی پیام معتبر نبود."
            com.example.security.SecurityRejectionReason.MALFORMED_FRAME,
            com.example.security.SecurityRejectionReason.UNSUPPORTED_PROTOCOL_VERSION,
            com.example.security.SecurityRejectionReason.FRAME_TOO_LARGE,
            com.example.security.SecurityRejectionReason.INVALID_DIRECTION ->
                "بسته شبکه نامعتبر بود و نادیده گرفته شد."
            com.example.security.SecurityRejectionReason.NONCE_LIMIT_EXCEEDED ->
                "سقف رمزنگاری نشست تکمیل شد؛ بازکلیدگذاری انجام می‌شود."
            com.example.security.SecurityRejectionReason.SESSION_CLOSED,
            com.example.security.SecurityRejectionReason.NO_ACTIVE_SESSION ->
                "نشست امن هم‌اکنون فعال نیست."
        }

    private fun onPeerChannelVerifiedOnActor(peerId: PeerId, wasAutoReconnect: Boolean) {
        if (lastErrorIsTransientSecurity) {
            lastErrorFa = null
            lastErrorIsTransientSecurity = false
        }
        connectingPeerIds.remove(peerId)
        reconnectJobs.remove(peerId)?.cancel()
        reconnectAttempts.remove(peerId)
        helloReceivedFromPeers.remove(peerId)
        disconnectedSinceMs.remove(peerId)
        disconnectProposedForPeer.remove(peerId)
        if (wasAutoReconnect) {
            successfulReconnections += 1L
        }

        sendPeerHelloOnActor(peerId)

        if (joiningAsGuest && raftNode == null) {
            val roomId = activeRoomId
            if (roomId != null) {
                joinTargetHostPeerId = peerId
                (joinTargetAddress as? PeerEndpointAddress.TcpAddress)?.let { addr ->
                    knownPeerEndpoints[peerId] = addr
                }
                initializeRaftAndStateMachine(
                    roomId = roomId,
                    initialClusterConfig = RaftClusterConfig.withNonVoters(
                        voters = listOf(peerId.toRaftNodeId()),
                        nonVoters = listOf(localNodeId)
                    )
                )
                phase = LiveSessionPhase.ACTIVE
            }
        }

        if (joiningAsGuest && stateMachine?.roomState?.participants?.containsKey(localPlayerId) != true) {
            sendJoinClusterRequestToPeer(peerId)
        }
        raftNode?.let { node ->
            maybeGossipPeerDirectoryOnActor(node, force = true)
        }
    }

    private fun onDecryptedSessionMessageOnActor(
        senderPeerId: PeerId,
        message: EncryptedSessionMessage
    ) {
        if (lastErrorIsTransientSecurity) {
            lastErrorFa = null
            lastErrorIsTransientSecurity = false
        }
        when (message) {
            is EncryptedSessionMessage.RaftRpc -> {
                // تضمین هویت فرستنده در مرز امنیتی: شناسه فرستنده مستقیماً از کانال AEAD احرازشده می‌آید.
                raftNode?.onMessage(senderPeerId.toRaftNodeId(), message.message)
                syncDraftLifecycleWithEsmFamilOnActor()
                raftNode?.let {
                    driveSpyLifecycleOnActor(it)
                    driveMafiaLifecycleOnActor(it)
                    driveCodenamesLifecycleOnActor(it)
                    driveUnoLifecycleOnActor(it)
                    driveHaftKhabisLifecycleOnActor(it)
                    driveDotsAndBoxesLifecycleOnActor(it)
                    driveChessLifecycleOnActor(it)
                    driveBattleshipHumanCommitRevealOnActor(it)
                    driveBattleshipLifecycleOnActor(it)
                    driveFootballLifecycleOnActor(it)
                    driveBluffHumanAndDealerOnActor(it)
                    driveBluffLifecycleOnActor(it)
                    driveTriviaDealerOnActor(it)
                    driveTriviaLifecycleOnActor(it)
                    driveSherYadetNareDealerOnActor(it)
                    driveGolYaPoochHumanCommitRevealOnActor(it)
                    driveGolYaPoochLifecycleOnActor(it)
                    driveDabernaDealerOnActor(it)
                    driveDabernaLifecycleOnActor(it)
                    driveKhafashiDealerOnActor(it)
                    driveSnakesAndLaddersDealerOnActor(it)
                    driveKahrobaDealerOnActor(it)
                    driveKahrobaLifecycleOnActor(it)
                    driveDastehJoorLifecycleOnActor(it)
                    driveTakhtehGachiLifecycleOnActor(it)
                    driveChaharBargLifecycleOnActor(it)
                    driveHokmLifecycleOnActor(it)
                    driveMenschLifecycleOnActor(it)
                }
            }
            is EncryptedSessionMessage.PeerHelloMetadata -> {
                if (message.peerId != senderPeerId) return
                val isFirstHelloOnChannel = helloReceivedFromPeers.add(senderPeerId)
                peerNames[senderPeerId] = message.displayName
                if (message.avatarToken.isNotBlank()) {
                    peerAvatarTokens[PlayerId(senderPeerId.value)] = message.avatarToken
                }
                if (message.listeningPort in 1..65_535) {
                    knownPeerEndpoints[senderPeerId] = PeerEndpointAddress.TcpAddress(
                        host = message.listeningHost,
                        port = message.listeningPort
                    )
                }
                verifyAndRegisterPeerHpkeKeyOnActor(
                    senderPeerId = senderPeerId,
                    hpkePublicKeysetBytes = message.hpkePublicKeysetBytes,
                    hpkeKeyBindingSignature = message.hpkeKeyBindingSignature
                )
                if (isFirstHelloOnChannel) {
                    sendPeerHelloOnActor(senderPeerId)
                }
                raftNode?.let { maybeGossipPeerDirectoryOnActor(it, force = true) }
            }
            is EncryptedSessionMessage.JoinClusterRequest -> {
                if (message.peerId != senderPeerId) return
                if (message.playerId.value != senderPeerId.value || BotPlayerCatalog.isBotPlayerId(message.playerId)) {
                    extraSecurityRejectionsCount++
                    return
                }
                peerNames[senderPeerId] = message.displayName
                if (message.avatarToken.isNotBlank()) {
                    peerAvatarTokens[message.playerId] = message.avatarToken
                }
                if (message.listeningPort in 1..65_535) {
                    knownPeerEndpoints[senderPeerId] = PeerEndpointAddress.TcpAddress(
                        host = message.listeningHost,
                        port = message.listeningPort
                    )
                }
                verifyAndRegisterPeerHpkeKeyOnActor(
                    senderPeerId = senderPeerId,
                    hpkePublicKeysetBytes = message.hpkePublicKeysetBytes,
                    hpkeKeyBindingSignature = message.hpkeKeyBindingSignature
                )
                if (senderPeerId !in pendingAdmissions) {
                    pendingAdmissions[senderPeerId] = PendingJoinerAdmission(
                        joinActionId = message.actionId,
                        playerId = message.playerId,
                        peerId = senderPeerId,
                        displayName = message.displayName
                    )
                }
                raftNode?.let { drivePendingAdmissionsOnActor(it) }
            }
            is EncryptedSessionMessage.ClientActionForward -> {
                val node = raftNode ?: return
                if (node.role == RaftRole.LEADER) {
                    if (!isAuthorizedForwardedAction(senderPeerId, message.actionId, message.envelope)) {
                        extraSecurityRejectionsCount++
                        return
                    }
                    node.proposeCommand(message.actionId, message.envelope, originPeerId = senderPeerId.value)
                }
            }
            is EncryptedSessionMessage.PeerDirectoryGossip -> {
                if (transport.kind == TransportKind.ONLINE_RELAY) return
                val allowLoopback = listeningEndpoint?.advertisedHost?.let(::isLoopbackHost) == true
                for (entry in message.peers) {
                    if (entry.peerId == localPeerId) continue
                    if (!isValidGossipEndpoint(entry.host, entry.port, allowLoopback)) {
                        extraSecurityRejectionsCount++
                        continue
                    }
                    val addr = PeerEndpointAddress.TcpAddress(entry.host, entry.port)
                    knownPeerEndpoints[entry.peerId] = addr
                    maybeInitiateMeshConnectionOnActor(entry.peerId, addr)
                }
            }
            is EncryptedSessionMessage.RoomSocialEvent -> {
                handleInboundSocialEventOnActor(senderPeerId, message)
            }
            is EncryptedSessionMessage.LiveCanvasDelta -> {
                val st = stateMachine?.activeGameStateAs(TakhtehGachiState::class.java)
                if (st != null &&
                    st.matchId == message.matchId &&
                    st.turnNumber == message.turnNumber &&
                    st.drawerPlayerId == message.senderPlayerId
                ) {
                    runCatching { TakhtehGachiStrokeCodec.decodeLiveDeltaPayload(message.payloadBytes) }
                        .onSuccess { (stroke, isEnd) ->
                            takhtehGachiDriver.onLiveCanvasDelta(stroke, isEnd)
                            publishSnapshot()
                        }
                }
            }
            is EncryptedSessionMessage.TakhtehGachiPrivateMessage -> {
                val st = stateMachine?.activeGameStateAs(TakhtehGachiState::class.java)
                if (st != null && st.matchId == message.matchId && st.turnNumber == message.turnNumber) {
                    when (message.subKind) {
                        EncryptedSessionMessage.TakhtehGachiPrivateMessage.SUBKIND_GUESS_SUBMIT -> {
                            if (st.dealerPlayerId == localPlayerId) {
                                takhtehGachiDriver.handlePrivateGuessAsDealer(
                                    state = st,
                                    dealerPlayerId = localPlayerId,
                                    guesserPlayerId = message.senderPlayerId,
                                    turnNumber = message.turnNumber,
                                    rawGuess = message.text,
                                    nowMs = clock.nowMs(),
                                    enqueueCommand = ::enqueueCommandOnActor,
                                    sendPrivateCloseHint = { target, mId, turn ->
                                        sendEncryptedToPeer(
                                            PeerId(target.value),
                                            EncryptedSessionMessage.TakhtehGachiPrivateMessage(
                                                matchId = mId,
                                                turnNumber = turn,
                                                senderPlayerId = localPlayerId,
                                                subKind = EncryptedSessionMessage.TakhtehGachiPrivateMessage.SUBKIND_CLOSE_HINT,
                                                text = "نزدیک شدی!"
                                            )
                                        )
                                    }
                                )
                            }
                        }
                        EncryptedSessionMessage.TakhtehGachiPrivateMessage.SUBKIND_CLOSE_HINT -> {
                            takhtehGachiDriver.onPrivateCloseHintReceived()
                            publishSnapshot()
                        }
                    }
                }
            }
        }
    }

    private fun maybeInitiateMeshConnectionOnActor(
        targetPeerId: PeerId,
        address: PeerEndpointAddress.TcpAddress
    ) {
        if (isShutDown.get() || phase == LiveSessionPhase.LEAVING) return
        if (securityManager.isPeerVerifiedAndConnected(targetPeerId)) return
        if (targetPeerId in connectingPeerIds) return
        // قانون شکست تساوی قطعی: همتایی که peerId کوچکتر دارد اتصال TCP را آغاز می‌کند تا اتصال تکراری شکل نگیرد.
        if (localPeerId.value >= targetPeerId.value) return
        connectingPeerIds += targetPeerId
        actorScope.launch {
            val res = transport.connect(address)
            if (res.isSuccess) {
                val connId = res.getOrNull()
                if (connId != null) {
                    connectingPeerByConn[connId] = targetPeerId
                }
            } else {
                connectingPeerIds.remove(targetPeerId)
            }
        }
    }

    private fun isAuthorizedForwardedAction(
        senderPeerId: PeerId,
        actionId: ActionId,
        envelope: VersionedPayloadEnvelope
    ): Boolean {
        val sm = stateMachine ?: return false
        val room = sm.roomState
        val senderPlayerId = PlayerId(senderPeerId.value)
        val senderParticipant = room.participants[senderPlayerId]
        val isSeatedActive = senderParticipant != null &&
            senderParticipant.status != ParticipantStatus.LEFT &&
            senderParticipant.status != ParticipantStatus.KICKED
        if (!isSeatedActive) return false

        return when (envelope.contentType) {
            VersionedPayloadEnvelope.CONTENT_TYPE_GOVERNANCE_COMMAND -> {
                val cmd = try {
                    RoomGovernanceCodec.decodeFromEnvelope(envelope)
                } catch (_: PayloadEnvelopeCodecException) {
                    return false
                } catch (_: IllegalArgumentException) {
                    return false
                }
                when (cmd) {
                    is RoomGovernanceCommand.CreateRoom -> false
                    is RoomGovernanceCommand.JoinRoom -> false
                    is RoomGovernanceCommand.ReconnectPlayer -> false
                    is RoomGovernanceCommand.MarkPlayerDisconnected -> false
                    is RoomGovernanceCommand.CompleteMatch ->
                        cmd.gameId == sm.activeGameId && sm.isActiveGameFinished
                    is RoomGovernanceCommand.LeaveRoom -> cmd.playerId == senderPlayerId
                    is RoomGovernanceCommand.KickPlayer -> cmd.actorPlayerId == senderPlayerId
                    is RoomGovernanceCommand.UpdateLobbySettings -> cmd.actorPlayerId == senderPlayerId
                    is RoomGovernanceCommand.SetPlayerReady -> cmd.playerId == senderPlayerId
                    is RoomGovernanceCommand.StartMatch -> cmd.actorPlayerId == senderPlayerId
                    is RoomGovernanceCommand.TransferHumanHost -> cmd.actorPlayerId == senderPlayerId
                    is RoomGovernanceCommand.ProposeEarlyTermination -> cmd.proposerPlayerId == senderPlayerId
                    is RoomGovernanceCommand.CastEarlyTerminationVote -> cmd.voterPlayerId == senderPlayerId
                    is RoomGovernanceCommand.ResolveEarlyTerminationTimeout -> true
                    is RoomGovernanceCommand.ProposeNextGameVote -> cmd.proposerId == senderPlayerId
                    is RoomGovernanceCommand.CastNextGameVote -> cmd.voterId == senderPlayerId
                    is RoomGovernanceCommand.ResolveNextGameVote -> true
                }
            }
            VersionedPayloadEnvelope.CONTENT_TYPE_GAME_COMMAND -> {
                val frame = try {
                    GameCommandWireCodec.unwrapFromEnvelope(envelope)
                } catch (_: PayloadEnvelopeCodecException) {
                    return false
                } catch (_: IllegalArgumentException) {
                    return false
                }
                if (frame.gameId != sm.activeGameId) return false
                val plugin = gameRegistry.findById(frame.gameId)
                if (plugin is com.example.game.core.EngineBackedGamePlugin<*, *>) {
                    try {
                        plugin.commandCodec.decodePayload(frame.gamePayload)
                    } catch (_: PayloadEnvelopeCodecException) {
                        return false
                    } catch (_: IllegalArgumentException) {
                        return false
                    }
                } else {
                    return false
                }
                val rawActionId = actionId.value
                val marker = "-actor:"
                val idx = rawActionId.lastIndexOf(marker)
                if (idx >= 0) {
                    val after = rawActionId.substring(idx + marker.length)
                    val end = after.indexOf('|').let { if (it >= 0) it else after.length }
                    val claimedActor = after.substring(0, end)
                    if (claimedActor != senderPlayerId.value) return false
                }
                true
            }
            else -> false
        }
    }

    private fun scheduleReconnectIfApplicableOnActor(peerId: PeerId) {
        if (isShutDown.get() || phase == LiveSessionPhase.LEAVING) return
        if (peerId in reconnectJobs) return
        val addr = knownPeerEndpoints[peerId] ?: return
        val isPrimaryInitiator = localPeerId.value < peerId.value
        val isFallbackInitiator = peerId == joinTargetHostPeerId
        if (!isPrimaryInitiator && !isFallbackInitiator) return

        val attempt = reconnectAttempts[peerId] ?: 0
        if (attempt >= reconnectPolicy.maxAttempts) return
        // برای جلوگیری از باز شدن هم‌زمان دو سوکت (simultaneous open)، سمت ثانویه فقط با تأخیر پشتیبان اقدام می‌کند.
        val baseDelayMs = reconnectPolicy.delayForAttempt(attempt)
        val delayMs = if (isPrimaryInitiator) baseDelayMs else baseDelayMs + 500L
        reconnectAttempts[peerId] = attempt + 1

        reconnectJobs[peerId] = actorScope.launch {
            delay(delayMs)
            reconnectJobs.remove(peerId)
            if (isShutDown.get() || phase == LiveSessionPhase.LEAVING) return@launch
            if (securityManager.isPeerVerifiedAndConnected(peerId)) return@launch
            val res = transport.connect(addr)
            if (res.isFailure) {
                scheduleReconnectIfApplicableOnActor(peerId)
            }
        }
    }

    private fun cancelAllReconnectJobs() {
        reconnectJobs.values.forEach { it.cancel() }
        reconnectJobs.clear()
    }

    private fun drivePendingCreateRoomOnActor(node: RaftNode) {
        val pending = pendingCreateRoom ?: return
        if (node.role != RaftRole.LEADER || !node.noOpCommittedInCurrentTerm) return
        val coord = coordinator ?: return
        val res = coord.governance.createRoom(
            actionId = pending.actionId,
            roomId = pending.roomId,
            mode = pending.mode,
            creatorPlayerId = localPlayerId,
            creatorNodeId = localNodeId,
            creatorDisplayName = pending.displayName,
            settings = pending.settings,
            originPeerId = localPeerId.value
        )
        if (res is ProposalResult.Accepted) {
            pendingCreateRoom = null
        }
    }

    private fun drivePendingAdmissionsOnActor(node: RaftNode) {
        if (node.role != RaftRole.LEADER || !node.noOpCommittedInCurrentTerm) return
        val coord = coordinator ?: return
        val room = stateMachine?.roomState ?: return
        if (room.phase == RoomPhase.UNINITIALIZED) return

        val completed = mutableListOf<PeerId>()
        for ((peerId, admission) in pendingAdmissions) {
            val targetNodeId = peerId.toRaftNodeId()
            // گام ۱ (§4.1): افزودن به‌عنوان Non-Voter (Learner)
            if (!node.clusterConfig.isMember(targetNodeId)) {
                if (!admission.addNonVoterProposed && node.canAcceptMembershipChangeNow()) {
                    val res = coord.governance.admitJoinerAsNonVoter(
                        nodeId = targetNodeId,
                        actionId = ActionId("add-learner-${activeRoomId?.value}-${peerId.value}")
                    )
                    if (res is MembershipChangeResult.Accepted) {
                        admission.addNonVoterProposed = true
                    }
                }
                continue
            }
            // گام ۲ (§4.1): ارتقا به Voter فقط پس از همگام‌سازی کامل Learner
            if (node.clusterConfig.isNonVoter(targetNodeId)) {
                if (!admission.promoteProposed &&
                    node.canAcceptMembershipChangeNow() &&
                    node.isLearnerCaughtUp(targetNodeId)
                ) {
                    val res = coord.governance.promoteCaughtUpJoinerToVoter(
                        nodeId = targetNodeId,
                        actionId = ActionId("promote-voter-${activeRoomId?.value}-${peerId.value}")
                    )
                    if (res is MembershipChangeResult.Accepted) {
                        admission.promoteProposed = true
                    }
                }
                continue
            }
            // گام ۳: ثبت عضویت در حاکمیت اتاق (`JoinRoom`)
            if (admission.playerId !in room.participants) {
                if (!admission.joinRoomProposed) {
                    val res = coord.governance.joinRoom(
                        actionId = admission.joinActionId,
                        playerId = admission.playerId,
                        nodeId = targetNodeId,
                        displayName = admission.displayName,
                        originPeerId = admission.peerId.value
                    )
                    if (res is ProposalResult.Accepted) {
                        admission.joinRoomProposed = true
                    }
                }
            } else {
                completed += peerId
            }
        }
        completed.forEach { pendingAdmissions.remove(it) }
    }

    private fun drivePeerLivenessOnActor(node: RaftNode) {
        if (isSoloAiSession || phase != LiveSessionPhase.ACTIVE) return
        if (node.role != RaftRole.LEADER || !node.noOpCommittedInCurrentTerm) return
        val coord = coordinator ?: return
        val room = stateMachine?.roomState ?: return
        if (room.phase != RoomPhase.LOBBY && room.phase != RoomPhase.IN_MATCH) return
        val nowMs = clock.nowMs()
        for ((pid, participant) in room.participants) {
            if (pid == localPlayerId || BotPlayerCatalog.isBotPlayerId(pid)) continue
            val peerId = PeerId(participant.nodeId.value)
            val isConnected = securityManager.isPeerVerifiedAndConnected(peerId)
            when (participant.status) {
                com.example.governance.ParticipantStatus.ACTIVE -> {
                    if (isConnected) {
                        disconnectedSinceMs.remove(peerId)
                        disconnectProposedForPeer.remove(peerId)
                    } else {
                        val since = disconnectedSinceMs.getOrPut(peerId) { nowMs }
                        if (nowMs - since >= disconnectGraceMs && disconnectProposedForPeer.add(peerId)) {
                            val actId = ActionId("disc-${activeRoomId?.value}-${pid.value}-${nowMs}")
                            coord.governance.markPlayerDisconnected(
                                actionId = actId,
                                playerId = pid,
                                permanentDeparture = false,
                                originPeerId = localPeerId.value
                            )
                        }
                    }
                }
                com.example.governance.ParticipantStatus.DISCONNECTED -> {
                    if (isConnected) {
                        disconnectedSinceMs.remove(peerId)
                        disconnectProposedForPeer.remove(peerId)
                        val actId = ActionId("reconn-${activeRoomId?.value}-${pid.value}-${nowMs}")
                        coord.governance.reconnectPlayer(
                            actionId = actId,
                            playerId = pid,
                            nodeId = participant.nodeId,
                            displayName = peerNames[peerId] ?: participant.displayName,
                            originPeerId = peerId.value
                        )
                    }
                }
                else -> Unit
            }
        }
    }

    private fun isLoopbackHost(host: String): Boolean {
        val h = host.trim().lowercase()
        return h == "localhost" || h == "::1" || h.startsWith("127.")
    }

    private fun isValidGossipEndpoint(host: String, port: Int, allowLoopback: Boolean): Boolean {
        if (port !in 1..65_535) return false
        val h = host.trim()
        if (h.isEmpty() || h.length > 128) return false
        if (h == "0.0.0.0" || h == "::" || h == "255.255.255.255") return false
        if (!allowLoopback && isLoopbackHost(h)) return false
        if (h.any { it.isWhitespace() || it.code < 0x21 }) return false
        return true
    }

    private fun maybeResendJoinClusterRequestOnActor() {
        if (!joiningAsGuest) return
        val room = stateMachine?.roomState
        if (room != null && localPlayerId in room.participants) return
        val now = clock.nowMs()
        if (now - lastJoinRequestSentAtMs < 150L) return
        val targetPeer = joinTargetHostPeerId ?: securityManager.verifiedPeerConnections().keys.firstOrNull() ?: return
        if (!securityManager.isPeerVerifiedAndConnected(targetPeer)) return
        sendJoinClusterRequestToPeer(targetPeer)
    }

    private fun sendJoinClusterRequestToPeer(targetPeer: PeerId) {
        val actionId = joinRequestActionId ?: return
        val roomId = activeRoomId ?: return
        val ep = listeningEndpoint
        lastJoinRequestSentAtMs = clock.nowMs()
        val bindingSig = HpkeKeyBindingAuth.signBinding(
            identityHandle = localIdentityHandle,
            roomId = roomId,
            hpkePublicKey = localHpkePublicKey
        )
        sendEncryptedToPeer(
            targetPeer,
            EncryptedSessionMessage.JoinClusterRequest(
                actionId = actionId,
                playerId = localPlayerId,
                peerId = localPeerId,
                displayName = localDisplayName,
                listeningHost = ep?.advertisedHost ?: "127.0.0.1",
                listeningPort = ep?.port ?: 0,
                hpkePublicKeysetBytes = localHpkePublicKey.keysetBytes,
                hpkeKeyBindingSignature = bindingSig,
                avatarToken = localAvatarToken
            )
        )
    }

    private fun verifyAndRegisterPeerHpkeKeyOnActor(
        senderPeerId: PeerId,
        hpkePublicKeysetBytes: ByteArray,
        hpkeKeyBindingSignature: ByteArray
    ) {
        if (hpkePublicKeysetBytes.isEmpty()) return
        val roomId = activeRoomId ?: return
        val trustRecord = trustStore.getRecord(senderPeerId)
        if (trustRecord == null || trustRecord.status != PeerVerificationStatus.VERIFIED) {
            extraSecurityRejectionsCount += 1L
            return
        }
        val validatedKey = PrivatePayloadSealer.validatePublicKeysetBytes(hpkePublicKeysetBytes).getOrElse {
            extraSecurityRejectionsCount += 1L
            return
        }
        val sigOk = HpkeKeyBindingAuth.verifyBinding(
            pinnedIdentity = trustRecord.pinnedIdentity,
            roomId = roomId,
            hpkePublicKey = validatedKey,
            signature = hpkeKeyBindingSignature
        )
        if (!sigOk) {
            extraSecurityRejectionsCount += 1L
            return
        }
        verifiedHpkePublicKeys[PlayerId(senderPeerId.value)] = validatedKey
    }

    private fun flushPendingForwardsOnActor() {
        if (pendingForwards.isEmpty()) return
        val node = raftNode ?: return
        val now = clock.nowMs()

        if (node.role == RaftRole.LEADER) {
            val done = mutableListOf<ActionId>()
            for ((actionId, pending) in pendingForwards) {
                when (node.proposeCommand(actionId, pending.envelope, originPeerId = localPeerId.value)) {
                    is ProposalResult.Accepted,
                    is ProposalResult.DuplicateActionId -> done += actionId
                    else -> Unit
                }
            }
            done.forEach { pendingForwards.remove(it) }
            return
        }

        val leaderNodeId = node.leaderId ?: return
        val leaderPeerId = PeerId(leaderNodeId.value)
        if (!securityManager.isPeerVerifiedAndConnected(leaderPeerId)) return

        val done = mutableListOf<ActionId>()
        for ((actionId, pending) in pendingForwards) {
            if (node.stateMachine.isActionApplied(actionId)) {
                done += actionId
                continue
            }
            if (now - pending.lastSentAtMs >= 160L) {
                pending.lastSentAtMs = now
                sendEncryptedToPeer(
                    leaderPeerId,
                    EncryptedSessionMessage.ClientActionForward(actionId, pending.envelope)
                )
            }
        }
        done.forEach { pendingForwards.remove(it) }
    }

    private fun maybeGossipPeerDirectoryOnActor(node: RaftNode, force: Boolean = false) {
        if (node.role != RaftRole.LEADER) return
        val now = clock.nowMs()
        if (!force && now - lastDirectoryGossipAtMs < 600L) return
        lastDirectoryGossipAtMs = now

        val entries = mutableListOf<PeerDirectoryEntry>()
        listeningEndpoint?.let { ep ->
            if (ep.port in 1..65_535) {
                entries += PeerDirectoryEntry(localPeerId, ep.advertisedHost, ep.port)
            }
        }
        for ((pid, addr) in knownPeerEndpoints) {
            entries += PeerDirectoryEntry(pid, addr.host, addr.port)
        }
        if (entries.size < 2) return
        val gossip = EncryptedSessionMessage.PeerDirectoryGossip(entries)
        for (peerId in securityManager.verifiedPeerConnections().keys) {
            sendEncryptedToPeer(peerId, gossip)
        }
    }

    private fun buildAndStoreEsmFamilCommitHashOnActor(roundIndex: Int, answers: Map<String, String>): ByteArray? {
        val roomId = activeRoomId ?: return null
        val esm = stateMachine?.activeGameStateAs(EsmFamilMatchState::class.java) ?: return null
        val matchKey = activeMatchSecretKey() ?: return null
        val sanitized = LinkedHashMap<String, String>(esm.config.categories.size)
        for (cat in esm.config.categories) {
            sanitized[cat] = answers[cat]?.trim().orEmpty()
        }
        val salt = com.example.game.core.HiddenStateCommitHelper.generateSalt(securityRandom)
        val payload = com.example.game.esmfamil.EsmFamilStateMachine.encodeCanonicalAnswers(esm.config.categories, sanitized)
        val commitHash = com.example.game.core.HiddenStateCommitHelper.computeScopedCommitment(
            roomId = roomId,
            gameId = com.example.game.esmfamil.EsmFamilConstants.GAME_ID,
            matchId = esm.matchId,
            roundNumber = roundIndex,
            playerId = localPlayerId,
            payload = payload,
            salt = salt
        )
        localEsmFamilRoundSecrets["$matchKey:r$roundIndex"] = sanitized to salt
        return commitHash
    }

    private fun syncDraftLifecycleWithEsmFamilOnActor() {
        val esm = stateMachine?.activeGameStateAs(EsmFamilMatchState::class.java)
        if (esm == null) {
            if (lastObservedRoundIndex != 0) {
                localDraftController.clearDraft()
                lastObservedRoundIndex = 0
                flushedRounds.clear()
            }
            return
        }
        val round = esm.currentRound
        when (esm.phase) {
            EsmFamilRoundPhase.READY_TO_START -> {
                val node = raftNode
                val room = stateMachine?.roomState
                if (node != null && node.role == RaftRole.LEADER && room != null && room.phase == RoomPhase.IN_MATCH) {
                    val startRoundActionId = ActionId(
                        "start-round-${activeRoomId?.value}-m${room.completedMatchCount}-r1"
                    )
                    if (!node.stateMachine.isActionApplied(startRoundActionId) &&
                        startRoundActionId !in pendingForwards
                    ) {
                        val cmd = EsmFamilCommand.StartRound(
                            roundIndex = 1,
                            nowLogicalMs = clock.nowMs()
                        )
                        node.proposeCommand(
                            actionId = startRoundActionId,
                            envelope = EsmFamilBinaryCodec.encodeToEnvelope(cmd),
                            originPeerId = localPeerId.value
                        )
                    }
                }
            }
            EsmFamilRoundPhase.WRITING -> {
                if (round != null && round.roundIndex != lastObservedRoundIndex) {
                    lastObservedRoundIndex = round.roundIndex
                    localDraftController.beginRoundDraft(round.roundIndex, esm.config.categories)
                }
            }
            EsmFamilRoundPhase.LOCKED_COLLECTING -> {
                if (round != null && localPlayerId !in round.flushedPlayers && round.roundIndex !in flushedRounds) {
                    flushedRounds += round.roundIndex
                    val frozen = localDraftController.lockForFlush(round.roundIndex)
                        ?: localDraftController.snapshot().entries
                    val commitHash = buildAndStoreEsmFamilCommitHashOnActor(round.roundIndex, frozen)
                    val flushCmd: EsmFamilCommand = if (commitHash != null) {
                        EsmFamilCommand.CommitFlushAnswers(
                            playerId = localPlayerId,
                            roundIndex = round.roundIndex,
                            commitmentHash = commitHash,
                            nowLogicalMs = maxOf(round.lastEventLogicalMs + 1L, clock.nowMs())
                        )
                    } else {
                        EsmFamilCommand.SubmitLockFlushAnswers(
                            playerId = localPlayerId,
                            roundIndex = round.roundIndex,
                            answersSnapshot = frozen,
                            nowLogicalMs = maxOf(round.lastEventLogicalMs + 1L, clock.nowMs())
                        )
                    }
                    val actionId = ActionId("flush-${activeRoomId?.value}-r${round.roundIndex}-${localPlayerId.value}")
                    enqueueCommandOnActor(actionId, EsmFamilBinaryCodec.encodeToEnvelope(flushCmd))
                }
            }
            EsmFamilRoundPhase.REVEALING_ANSWERS -> {
                if (round != null &&
                    localPlayerId in round.answerCommitmentsByPlayer &&
                    localPlayerId !in round.revealedPlayers
                ) {
                    val matchKey = activeMatchSecretKey() ?: return
                    val secret = localEsmFamilRoundSecrets["$matchKey:r${round.roundIndex}"] ?: return
                    val revActionId = ActionId("rev-${activeRoomId?.value}-r${round.roundIndex}-${localPlayerId.value}")
                    val node = raftNode
                    if (node != null && !node.stateMachine.isActionApplied(revActionId) && revActionId !in pendingForwards) {
                        enqueueCommandOnActor(
                            revActionId,
                            EsmFamilBinaryCodec.encodeToEnvelope(
                                EsmFamilCommand.RevealAnswers(
                                    playerId = localPlayerId,
                                    roundIndex = round.roundIndex,
                                    answersSnapshot = secret.first,
                                    salt = secret.second,
                                    nowLogicalMs = maxOf(round.lastEventLogicalMs + 1L, clock.nowMs())
                                )
                            )
                        )
                    }
                }
            }
            EsmFamilRoundPhase.REVIEW_AND_SCORING -> {
                if (round != null) {
                    localDraftController.markCommittedRevealed(round.roundIndex)
                }
            }
            EsmFamilRoundPhase.ROUND_RESULTS,
            EsmFamilRoundPhase.MATCH_FINISHED -> {
                localDraftController.clearDraft()
            }
            else -> Unit
        }
    }

    private fun buildSnapshotTimerInput(): SessionTimerInput {
        val sm = stateMachine ?: return SessionTimerInput(activeRoomId = activeRoomId, roomState = null)
        return SessionTimerInput(
            activeRoomId = activeRoomId,
            roomState = sm.roomState,
            esmFamil = currentEsmFamilState(),
            dotsAndBoxes = currentDotsAndBoxesState(),
            mensch = currentMenschState(),
            spy = currentSpyState(),
            codenames = currentCodenamesState(),
            uno = currentUnoState(),
            haftKhabis = currentHaftKhabisState(),
            chaharBarg = currentChaharBargState(),
            hokm = currentHokmState(),
            khafashi = currentKhafashiState(),
            yogi = currentYogiState(),
            mafia = currentMafiaState(),
            pantomime = currentPantomimeState(),
            sherYadetNare = currentSherYadetNareState(),
            dastehJoor = currentDastehJoorState(),
            takhtehGachi = currentTakhtehGachiState()
        )
    }

    private fun buildActiveTimerInput(): SessionTimerInput {
        val sm = stateMachine ?: return SessionTimerInput(activeRoomId = activeRoomId, roomState = null)
        return SessionTimerInput(
            activeRoomId = activeRoomId,
            roomState = sm.roomState,
            esmFamil = sm.activeGameStateAs(EsmFamilMatchState::class.java),
            dotsAndBoxes = sm.activeGameStateAs(DotsAndBoxesMatchState::class.java),
            mensch = sm.activeGameStateAs(MenschMatchState::class.java),
            spy = sm.activeGameStateAs(SpyMatchState::class.java),
            codenames = sm.activeGameStateAs(CodenamesMatchState::class.java),
            uno = sm.activeGameStateAs(UnoMatchState::class.java),
            haftKhabis = sm.activeGameStateAs(HaftKhabisMatchState::class.java),
            chaharBarg = sm.activeGameStateAs(ChaharBargMatchState::class.java),
            hokm = sm.activeGameStateAs(HokmMatchState::class.java),
            khafashi = sm.activeGameStateAs(KhafashiMatchState::class.java),
            yogi = sm.activeGameStateAs(YogiMatchState::class.java),
            mafia = sm.activeGameStateAs(MafiaMatchState::class.java),
            pantomime = sm.activeGameStateAs(PantomimeState::class.java),
            sherYadetNare = sm.activeGameStateAs(SherYadetNareState::class.java),
            dastehJoor = sm.activeGameStateAs(DastehJoorState::class.java),
            takhtehGachi = sm.activeGameStateAs(TakhtehGachiState::class.java)
        )
    }

    private fun computeSyncedTimersSnapshotOnActor(nowMs: Long): Map<String, Long> =
        timerCoordinator.computeSyncedTimersSnapshot(buildSnapshotTimerInput(), nowMs)

    private fun driveLogicalTimeoutsOnActor(node: RaftNode) {
        if (node.role != RaftRole.LEADER || !node.noOpCommittedInCurrentTerm) return
        val nowMs = clock.nowMs()
        val input = buildActiveTimerInput()
        timerCoordinator.driveLogicalTimeouts(
            input = input,
            isLeaderWithCommittedNoOp = true,
            nowMs = nowMs,
            isActionApplied = node.stateMachine::isActionApplied,
            proposeCommand = { id, env -> node.proposeCommand(id, env, originPeerId = localPeerId.value) },
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            onDriveUnoTimeout = { anchoredRemaining ->
                unoDriver.driveTurnTimeout(
                    uno = input.uno,
                    isLeaderWithCommittedNoOp = true,
                    nowMs = nowMs,
                    localAnchoredRemainingMs = anchoredRemaining,
                    isActionApplied = node.stateMachine::isActionApplied,
                    proposeCommand = { id, env -> node.proposeCommand(id, env, originPeerId = localPeerId.value) }
                )
            },
            onDriveHaftKhabisTimeout = { anchoredRemaining ->
                haftKhabisDriver.driveTurnTimeout(
                    hk = input.haftKhabis,
                    isLeaderWithCommittedNoOp = true,
                    nowMs = nowMs,
                    localAnchoredRemainingMs = anchoredRemaining,
                    isActionApplied = node.stateMachine::isActionApplied,
                    proposeCommand = { id, env -> node.proposeCommand(id, env, originPeerId = localPeerId.value) }
                )
            },
            onDriveChaharBargTimeout = { anchoredRemaining ->
                chaharBargDriver.driveTurnTimeout(
                    roomId = activeRoomId,
                    cb = input.chaharBarg,
                    localPlayerId = localPlayerId,
                    localHpkeKeyPair = localHpkeKeyPair,
                    sealerHook = hpkeSealerHook,
                    isLeaderWithCommittedNoOp = true,
                    nowMs = nowMs,
                    localAnchoredRemainingMs = anchoredRemaining,
                    isActionPendingOrApplied = { actionId ->
                        node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
                    },
                    proposeCommand = { id, env -> node.proposeCommand(id, env, originPeerId = localPeerId.value) }
                )
            },
            onDriveHokmTimeout = { anchoredRemaining ->
                hokmDriver.driveTurnTimeout(
                    roomId = activeRoomId,
                    hokm = input.hokm,
                    localPlayerId = localPlayerId,
                    localHpkeKeyPair = localHpkeKeyPair,
                    sealerHook = hpkeSealerHook,
                    isLeaderWithCommittedNoOp = true,
                    nowMs = nowMs,
                    localAnchoredRemainingMs = anchoredRemaining,
                    isActionPendingOrApplied = { actionId ->
                        node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
                    },
                    proposeCommand = { id, env -> node.proposeCommand(id, env, originPeerId = localPeerId.value) }
                )
            }
        )
    }

    private fun driveSpyLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        spyDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            state = stateMachine?.activeGameStateAs(SpyMatchState::class.java),
            localPlayerId = localPlayerId,
            localHpkeKeyPair = localHpkeKeyPair,
            verifiedHpkePublicKeys = verifiedHpkePublicKeys,
            sealerHook = hpkeSealerHook,
            securityRandom = securityRandom,
            isLeader = node.role == RaftRole.LEADER,
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            proposeCommand = { actionId, envelope ->
                node.proposeCommand(actionId = actionId, envelope = envelope, originPeerId = localPeerId.value)
            },
            enqueueCommand = { actionId, envelope -> enqueueCommandOnActor(actionId, envelope) },
            onErrorFa = { lastErrorFa = it }
        )
    }

    private fun driveMafiaLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        mafiaDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            state = stateMachine?.activeGameStateAs(MafiaMatchState::class.java),
            localPlayerId = localPlayerId,
            localHpkeKeyPair = localHpkeKeyPair,
            verifiedHpkePublicKeys = verifiedHpkePublicKeys,
            sealerHook = hpkeSealerHook,
            securityRandom = securityRandom,
            isLeader = node.role == RaftRole.LEADER,
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            proposeCommand = { actionId, envelope ->
                node.proposeCommand(actionId = actionId, envelope = envelope, originPeerId = localPeerId.value)
            },
            enqueueCommand = { actionId, envelope -> enqueueCommandOnActor(actionId, envelope) },
            onErrorFa = { lastErrorFa = it }
        )
    }

    private fun driveCodenamesLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        codenamesDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            state = stateMachine?.activeGameStateAs(CodenamesMatchState::class.java),
            localPlayerId = localPlayerId,
            localHpkeKeyPair = localHpkeKeyPair,
            verifiedHpkePublicKeys = verifiedHpkePublicKeys,
            sealerHook = hpkeSealerHook,
            securityRandom = securityRandom,
            isLeader = node.role == RaftRole.LEADER,
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            proposeCommand = { actionId, envelope ->
                node.proposeCommand(actionId = actionId, envelope = envelope, originPeerId = localPeerId.value)
            },
            enqueueCommand = { actionId, envelope -> enqueueCommandOnActor(actionId, envelope) },
            onErrorFa = { lastErrorFa = it }
        )
    }

    private fun driveUnoLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        unoDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            state = stateMachine?.activeGameStateAs(UnoMatchState::class.java),
            localPlayerId = localPlayerId,
            localHpkeKeyPair = localHpkeKeyPair,
            verifiedHpkePublicKeys = verifiedHpkePublicKeys,
            sealerHook = hpkeSealerHook,
            securityRandom = securityRandom,
            isLeader = node.role == RaftRole.LEADER,
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            proposeCommand = { id, env -> node.proposeCommand(id, env, originPeerId = localPeerId.value) },
            enqueueCommand = ::enqueueCommandOnActor,
            onErrorFa = { lastErrorFa = it },
            onBotEmoteEvent = ::maybeTriggerBotEmoteOnActor
        )
    }

    private fun driveHaftKhabisLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        haftKhabisDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            state = stateMachine?.activeGameStateAs(HaftKhabisMatchState::class.java),
            localPlayerId = localPlayerId,
            localHpkeKeyPair = localHpkeKeyPair,
            verifiedHpkePublicKeys = verifiedHpkePublicKeys,
            sealerHook = hpkeSealerHook,
            securityRandom = securityRandom,
            isLeader = node.role == RaftRole.LEADER,
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            proposeCommand = { id, env -> node.proposeCommand(id, env, originPeerId = localPeerId.value) },
            enqueueCommand = ::enqueueCommandOnActor,
            onErrorFa = { lastErrorFa = it },
            onBotEmoteEvent = ::maybeTriggerBotEmoteOnActor
        )
    }

    suspend fun sendReaction(emoji: String): Result<Unit> = onActor {
        if (isShutDown.get() || phase != LiveSessionPhase.ACTIVE) {
            return@onActor Result.failure(IllegalStateException("نشست فعال نیست."))
        }
        val clean = emoji.trim()
        if (clean !in RoomSocialLimits.QUICK_REACTIONS) {
            return@onActor Result.failure(IllegalArgumentException("واکنش انتخاب‌شده معتبر نیست."))
        }
        val nowMs = clock.nowMs()
        if (lastOutboundReactionMs != Long.MIN_VALUE &&
            nowMs - lastOutboundReactionMs < RoomSocialLimits.MIN_OUTBOUND_REACTION_INTERVAL_MS
        ) {
            return@onActor Result.failure(IllegalStateException("لطفاً کمی صبر کنید."))
        }
        lastOutboundReactionMs = nowMs
        val msgId = "rx-${localPeerId.value.take(12)}-${socialSeq.incrementAndGet()}"
        val event = EncryptedSessionMessage.RoomSocialEvent(
            messageId = msgId,
            senderPlayerId = localPlayerId,
            kind = RoomSocialKind.REACTION,
            payloadText = clean
        )
        broadcastSocialEventOnActor(event)
        socialManager.recordFloatingReaction(
            id = msgId,
            senderPlayerId = localPlayerId,
            displayName = localDisplayName.ifBlank { "شما" },
            emoji = clean,
            nowMs = nowMs
        )
        // Friendly playful bot reaction reply in Solo-AI matches
        if (isSoloAiSession) {
            val bots = stateMachine?.roomState?.activeParticipants
                ?.filter { BotPlayerCatalog.isBotPlayerId(it.playerId) }
                .orEmpty()
            if (bots.isNotEmpty()) {
                val replyHash = (msgId.hashCode() and 0x7fffffff)
                if (replyHash % 100 < 68) {
                    val bot = bots[replyHash % bots.size]
                    val botReplies = listOf("😄", "👏", "🔥", "🤝", "😎", "🎉")
                    val replyEmoji = botReplies[replyHash % botReplies.size]
                    val botShort = bot.displayName.replace("(ربات)", "").trim().ifEmpty { "ربات" }
                    socialManager.recordFloatingReaction(
                        id = "rx-bot-${socialSeq.incrementAndGet()}",
                        senderPlayerId = bot.playerId,
                        displayName = botShort,
                        emoji = replyEmoji,
                        nowMs = nowMs + 120L
                    )
                }
            }
        }
        publishSnapshot()
        Result.success(Unit)
    }

    suspend fun sendTabletopEmote(emoteId: String): Result<Unit> = onActor {
        if (isShutDown.get() || phase != LiveSessionPhase.ACTIVE) {
            return@onActor Result.failure(IllegalStateException("نشست فعال نیست."))
        }
        val def = TabletopEmotes.findById(emoteId)
            ?: return@onActor Result.failure(IllegalArgumentException("کل‌کل انتخاب‌شده معتبر نیست."))
        val wirePayload = TabletopEmotes.encodeWirePayload(def.id)
            ?: return@onActor Result.failure(IllegalArgumentException("کل‌کل انتخاب‌شده معتبر نیست."))
        val nowMs = clock.nowMs()
        if (lastOutboundEmoteMs != Long.MIN_VALUE &&
            nowMs - lastOutboundEmoteMs < TabletopEmotes.OUTBOUND_COOLDOWN_MS
        ) {
            return@onActor Result.failure(IllegalStateException("ارسال کل‌کل خیلی سریع است؛ لحظه‌ای صبر کنید."))
        }
        lastOutboundEmoteMs = nowMs
        val msgId = "em-${localPeerId.value.take(12)}-${socialSeq.incrementAndGet()}"
        val event = EncryptedSessionMessage.RoomSocialEvent(
            messageId = msgId,
            senderPlayerId = localPlayerId,
            kind = RoomSocialKind.CHAT,
            payloadText = wirePayload
        )
        broadcastSocialEventOnActor(event)
        socialManager.recordTabletopEmote(
            id = msgId,
            senderPlayerId = localPlayerId,
            displayName = localDisplayName.ifBlank { "شما" },
            def = def,
            nowMs = nowMs
        )
        publishSnapshot()
        Result.success(Unit)
    }

    suspend fun sendChatMessage(rawText: String): Result<Unit> = onActor {
        if (isShutDown.get() || phase != LiveSessionPhase.ACTIVE) {
            return@onActor Result.failure(IllegalStateException("نشست فعال نیست."))
        }
        val clean = rawText.trim().take(RoomSocialLimits.MAX_CHAT_TEXT_CHARS)
        if (clean.isEmpty()) {
            return@onActor Result.failure(IllegalArgumentException("متن پیام خالی است."))
        }
        val nowMs = clock.nowMs()
        if (lastOutboundChatMs != Long.MIN_VALUE &&
            nowMs - lastOutboundChatMs < RoomSocialLimits.MIN_OUTBOUND_CHAT_INTERVAL_MS
        ) {
            return@onActor Result.failure(IllegalStateException("ارسال پیام خیلی سریع است؛ لحظه‌ای صبر کنید."))
        }
        lastOutboundChatMs = nowMs
        val msgId = "ch-${localPeerId.value.take(12)}-${socialSeq.incrementAndGet()}"
        val event = EncryptedSessionMessage.RoomSocialEvent(
            messageId = msgId,
            senderPlayerId = localPlayerId,
            kind = RoomSocialKind.CHAT,
            payloadText = clean
        )
        broadcastSocialEventOnActor(event)
        socialManager.recordChatMessage(
            id = msgId,
            senderPlayerId = localPlayerId,
            displayName = localDisplayName.ifBlank { "شما" },
            avatarToken = localAvatarToken,
            text = clean,
            nowMs = nowMs,
            isLocal = true
        )
        publishSnapshot()
        Result.success(Unit)
    }

    private fun recordSeenSocialEventId(messageId: String): Boolean {
        if (!seenSocialEventIds.add(messageId)) return false
        while (seenSocialEventIds.size > MAX_SEEN_SOCIAL_EVENT_IDS) {
            val iterator = seenSocialEventIds.iterator()
            if (!iterator.hasNext()) break
            iterator.next()
            iterator.remove()
        }
        return true
    }

    private fun broadcastSocialEventOnActor(event: EncryptedSessionMessage.RoomSocialEvent) {
        recordSeenSocialEventId(event.messageId)
        for (peerId in securityManager.verifiedPeerConnections().keys) {
            sendEncryptedToPeer(peerId, event)
        }
    }

    private fun handleInboundSocialEventOnActor(
        senderPeerId: PeerId,
        event: EncryptedSessionMessage.RoomSocialEvent
    ) {
        if (event.senderPlayerId.value != senderPeerId.value) return
        if (!recordSeenSocialEventId(event.messageId)) return
        val nowMs = clock.nowMs()
        val displayName = stateMachine?.roomState?.participants?.get(event.senderPlayerId)?.displayName
            ?: peerNames[senderPeerId]
            ?: "بازیکن"
        when (event.kind) {
            RoomSocialKind.REACTION -> {
                val emoji = event.payloadText.trim()
                if (emoji !in RoomSocialLimits.QUICK_REACTIONS) return
                val prev = lastInboundReactionMsByPeer[senderPeerId]
                if (prev != null && nowMs - prev < RoomSocialLimits.MIN_INBOUND_REACTION_INTERVAL_MS) return
                lastInboundReactionMsByPeer[senderPeerId] = nowMs
                socialManager.recordFloatingReaction(
                    id = event.messageId,
                    senderPlayerId = event.senderPlayerId,
                    displayName = displayName,
                    emoji = emoji,
                    nowMs = nowMs
                )
            }
            RoomSocialKind.CHAT -> {
                val emoteDef = TabletopEmotes.parseWirePayload(event.payloadText)
                if (emoteDef != null) {
                    val prevEmote = lastInboundEmoteMsByPeer[senderPeerId]
                    if (prevEmote != null && nowMs - prevEmote < TabletopEmotes.INBOUND_PEER_COOLDOWN_MS) return
                    lastInboundEmoteMsByPeer[senderPeerId] = nowMs
                    socialManager.recordTabletopEmote(
                        id = event.messageId,
                        senderPlayerId = event.senderPlayerId,
                        displayName = displayName,
                        def = emoteDef,
                        nowMs = nowMs
                    )
                    return
                }
                if (TabletopEmotes.isEmotePayload(event.payloadText)) return
                val text = event.payloadText.trim().take(RoomSocialLimits.MAX_CHAT_TEXT_CHARS)
                if (text.isEmpty()) return
                val prev = lastInboundChatMsByPeer[senderPeerId]
                if (prev != null && nowMs - prev < RoomSocialLimits.MIN_INBOUND_CHAT_INTERVAL_MS) return
                lastInboundChatMsByPeer[senderPeerId] = nowMs
                socialManager.recordChatMessage(
                    id = event.messageId,
                    senderPlayerId = event.senderPlayerId,
                    displayName = displayName,
                    avatarToken = peerAvatarTokens[event.senderPlayerId].orEmpty(),
                    text = text,
                    nowMs = nowMs,
                    isLocal = false
                )
            }
        }
    }

    private fun maybeTriggerBotEmoteOnActor(
        eventKey: String,
        botPlayerId: PlayerId,
        candidateEmoteIds: List<String>,
        nowMs: Long
    ) {
        val def = botCoordinator.selectBotEmoteIfAllowed(
            eventKey = eventKey,
            botPlayerId = botPlayerId,
            candidateEmoteIds = candidateEmoteIds,
            nowMs = nowMs
        ) ?: return
        val botName = botCoordinator.resolveBotDisplayName(
            roomDisplayName = stateMachine?.roomState?.participants?.get(botPlayerId)?.displayName,
            botPlayerId = botPlayerId
        )
        socialManager.recordTabletopEmote(
            id = "bot-em-${botPlayerId.value}-${socialSeq.incrementAndGet()}",
            senderPlayerId = botPlayerId,
            displayName = botName,
            def = def,
            nowMs = nowMs
        )
    }

    private fun sendEncryptedToPeer(peerId: PeerId, message: EncryptedSessionMessage) {
        val sealed = securityManager.sealForPeer(peerId, message) ?: return
        val (connId, wireBytes) = sealed
        actorScope.launch {
            transport.sendFrame(connId, wireBytes)
        }
    }

    private fun currentEsmFamilState(): EsmFamilMatchState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(EsmFamilMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(EsmFamilMatchState::class.java)
        }
    }

    private fun currentDotsAndBoxesState(): DotsAndBoxesMatchState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(DotsAndBoxesMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(DotsAndBoxesMatchState::class.java)
        }
    }

    private fun currentSpyState(): SpyMatchState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(SpyMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(SpyMatchState::class.java)
        }
    }

    private fun currentCodenamesState(): CodenamesMatchState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(CodenamesMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(CodenamesMatchState::class.java)
        }
    }

    private fun currentUnoState(): UnoMatchState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(UnoMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(UnoMatchState::class.java)
        }
    }

    private fun driveDotsAndBoxesLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        dotsAndBoxesDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            completedMatchCount = room.completedMatchCount,
            state = stateMachine?.activeGameStateAs(DotsAndBoxesMatchState::class.java),
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            enqueueCommand = ::enqueueCommandOnActor,
            onBotEmoteEvent = ::maybeTriggerBotEmoteOnActor,
            computeScope = actorScope,
            liveContextProvider = {
                val sm = stateMachine
                if (sm == null) Triple(RoomPhase.LOBBY, -1, null) else
                Triple(sm.roomState.phase, sm.roomState.completedMatchCount, sm.activeGameStateAs(DotsAndBoxesMatchState::class.java))
            },
            isStillLeaderWithNoOp = {
                !isShutDown.get() && activeRoomId == roomId && raftNode === node &&
                    node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm
            },
            liveNowMsProvider = { clock.nowMs() }
        )
    }

    private fun driveChessLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        chessDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            completedMatchCount = room.completedMatchCount,
            state = stateMachine?.activeGameStateAs(ChessMatchState::class.java),
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            enqueueCommand = ::enqueueCommandOnActor,
            onBotEmoteEvent = ::maybeTriggerBotEmoteOnActor,
            computeScope = actorScope,
            liveContextProvider = {
                val sm = stateMachine
                if (sm == null) Triple(RoomPhase.LOBBY, -1, null) else
                Triple(sm.roomState.phase, sm.roomState.completedMatchCount, sm.activeGameStateAs(ChessMatchState::class.java))
            },
            isStillLeaderWithNoOp = {
                !isShutDown.get() && activeRoomId == roomId && raftNode === node &&
                    node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm
            },
            liveNowMsProvider = { clock.nowMs() }
        )
    }

    private fun driveBattleshipHumanCommitRevealOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val sm = stateMachine ?: return
        if (sm.roomState.phase != RoomPhase.IN_MATCH) return
        val bs = sm.activeGameStateAs(BattleshipMatchState::class.java) ?: return
        val matchCount = sm.roomState.completedMatchCount
        val matchKey = "${roomId.value}:m$matchCount"
        val secret = localBattleshipFleets["$matchKey:${localPlayerId.value}"] ?: return
        val (ships, salt) = secret
        val logicalMs = maxOf(bs.lastEventLogicalMs + 1L, clock.nowMs())
        val isPendingOrApplied = { id: ActionId ->
            node.stateMachine.isActionApplied(id) || id in pendingForwards
        }
        when (bs.phase) {
            com.example.game.battleship.BattleshipPhase.BATTLE -> {
                if (bs.pendingDefenderPlayerId != localPlayerId) return
                val localDefBoard = bs.boardOf(localPlayerId).copy(ships = ships)
                val sonarCenter = bs.pendingSonarCenter
                if (sonarCenter != null) {
                    val respId = ActionId(
                        "bs-rson-${roomId.value}-m$matchCount-s${bs.sequenceNumber}-actor:${localPlayerId.value}|"
                    )
                    if (!isPendingOrApplied(respId)) {
                        val ping = com.example.game.battleship.BattleshipRulesEngine.computeSonarPing(
                            gridSize = bs.gridSize,
                            defenderBoard = localDefBoard,
                            centerRow = sonarCenter.row,
                            centerCol = sonarCenter.col,
                            turnNumber = bs.turnNumber
                        )
                        enqueueCommandOnActor(
                            respId,
                            com.example.game.battleship.BattleshipWireCodec.encodeToEnvelope(
                                BattleshipCommand.RespondSonar(ping.detectedShipCells, logicalMs)
                            )
                        )
                    }
                    return
                }
                val targets = when {
                    bs.pendingShotCell != null -> listOf(bs.pendingShotCell)
                    bs.pendingSalvoCells.isNotEmpty() -> bs.pendingSalvoCells
                    else -> emptyList()
                }
                if (targets.isNotEmpty()) {
                    val respId = ActionId(
                        "bs-rshot-${roomId.value}-m$matchCount-s${bs.sequenceNumber}-actor:${localPlayerId.value}|"
                    )
                    if (!isPendingOrApplied(respId)) {
                        var working = localDefBoard
                        val outcomes = mutableListOf<com.example.game.battleship.ShotOutcomeEntry>()
                        val newlySunk = mutableListOf<PlacedShip>()
                        for (t in targets) {
                            val r = com.example.game.battleship.BattleshipRulesEngine.resolveSingleShot(
                                bs.gridSize,
                                working,
                                t,
                                bs.config.noAdjacentShips
                            )
                            working = r.updatedBoard
                            outcomes += com.example.game.battleship.ShotOutcomeEntry(t, r.outcome, r.sunkShip?.type)
                            r.sunkShip?.let { newlySunk += it }
                        }
                        enqueueCommandOnActor(
                            respId,
                            com.example.game.battleship.BattleshipWireCodec.encodeToEnvelope(
                                BattleshipCommand.RespondShot(outcomes, newlySunk, logicalMs)
                            )
                        )
                    }
                }
            }
            com.example.game.battleship.BattleshipPhase.MATCH_FINISHED -> {
                val ownBoard = bs.boardOf(localPlayerId)
                if (ownBoard.fleetCommitmentHash != null && ownBoard.revealedShipsVerified == null) {
                    val revealId = ActionId(
                        "bs-reveal-${roomId.value}-m$matchCount-actor:${localPlayerId.value}|"
                    )
                    if (!isPendingOrApplied(revealId)) {
                        enqueueCommandOnActor(
                            revealId,
                            com.example.game.battleship.BattleshipWireCodec.encodeToEnvelope(
                                BattleshipCommand.RevealFleet(ships, salt, logicalMs)
                            )
                        )
                    }
                }
            }
            else -> Unit
        }
    }

    private fun driveGolYaPoochHumanCommitRevealOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val sm = stateMachine ?: return
        if (sm.roomState.phase != RoomPhase.IN_MATCH) return
        val gp = sm.activeGameStateAs(GolYaPoochMatchState::class.java) ?: return
        if (!gp.isOnHidingSide(localPlayerId)) return
        val matchCount = sm.roomState.completedMatchCount
        val secret = localGolYaPoochChoices["${roomId.value}:m$matchCount:r${gp.roundNumber}"] ?: return
        val (handIndex, isShahGol, salt) = secret
        val logicalMs = maxOf(gp.lastEventLogicalMs + 1L, clock.nowMs())
        val isPendingOrApplied = { id: ActionId ->
            node.stateMachine.isActionApplied(id) || id in pendingForwards
        }
        when (gp.phase) {
            com.example.game.golyapooch.GolYaPoochPhase.AWAITING_POOCH_CHECK -> {
                val pendingIdx = gp.pendingPoochHandIndex ?: return
                val chkId = ActionId(
                    "gp-pchk-${roomId.value}-m$matchCount-s${gp.sequenceNumber}-actor:${localPlayerId.value}|"
                )
                if (!isPendingOrApplied(chkId)) {
                    val containsGol = handIndex == pendingIdx
                    enqueueCommandOnActor(
                        chkId,
                        com.example.game.golyapooch.GolYaPoochWireCodec.encodeToEnvelope(
                            GolYaPoochCommand.RespondPoochCheck(
                                handIndex = pendingIdx,
                                containsGol = containsGol,
                                isShahGol = isShahGol,
                                saltIfGol = if (containsGol) salt else null,
                                nowLogicalMs = logicalMs
                            )
                        )
                    )
                }
            }
            com.example.game.golyapooch.GolYaPoochPhase.AWAITING_REVEAL -> {
                val revId = ActionId(
                    "gp-rev-${roomId.value}-m$matchCount-s${gp.sequenceNumber}-actor:${localPlayerId.value}|"
                )
                if (!isPendingOrApplied(revId)) {
                    enqueueCommandOnActor(
                        revId,
                        com.example.game.golyapooch.GolYaPoochWireCodec.encodeToEnvelope(
                            GolYaPoochCommand.RevealGol(handIndex, isShahGol, salt, logicalMs)
                        )
                    )
                }
            }
            else -> Unit
        }
    }

    private fun getOrOpenLocalBluffEntriesOnActor(
        roomId: RoomId,
        matchCount: Int,
        bl: BluffMatchState
    ): Map<DeckSlotRef, com.example.game.carddeck.SecretCardSlotEntry>? {
        val matchKey = "${roomId.value}:m$matchCount"
        dealerBluffEntries[matchKey]?.let { return it }
        localBluffHandCache[matchKey]?.let { return it }
        if (!bl.isSealedMode) return null
        val opened = com.example.game.bluff.BluffDealGenerator.openLocalInitialHand(
            roomId = roomId,
            matchState = bl,
            localPlayerId = localPlayerId,
            localHpkeKeyPair = localHpkeKeyPair,
            sealerHook = hpkeSealerHook
        ).getOrNull() ?: return null
        val map = opened.associateBy { it.slotRef }
        localBluffHandCache[matchKey] = map
        return map
    }

    private fun driveBluffHumanAndDealerOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val sm = stateMachine ?: return
        if (sm.roomState.phase != RoomPhase.IN_MATCH) return
        val bl = sm.activeGameStateAs(BluffMatchState::class.java) ?: return
        val matchCount = sm.roomState.completedMatchCount
        val matchKey = "${roomId.value}:m$matchCount"
        val logicalMs = maxOf(bl.lastEventLogicalMs + 1L, clock.nowMs())
        val isPendingOrApplied = { id: ActionId ->
            node.stateMachine.isActionApplied(id) || id in pendingForwards
        }
        if (node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm && !bl.isSealedMode && bl.sequenceNumber == 0L) {
            val dealActionId = ActionId("bluff-deal-${roomId.value}-m$matchCount-actor:${localPlayerId.value}|")
            if (matchKey in dealerBluffEntries || isPendingOrApplied(dealActionId)) return
            val keyMap = LinkedHashMap<PlayerId, HpkePublicKey>(bl.seatOrder.size)
            for (pid in bl.seatOrder) {
                val key = if (pid == localPlayerId || BotPlayerCatalog.isBotPlayerId(pid)) {
                    localHpkePublicKey
                } else {
                    verifiedHpkePublicKeys[pid]
                } ?: return
                keyMap[pid] = key
            }
            val pkg = com.example.game.bluff.BluffDealGenerator.generateAndSealDeal(
                roomId = roomId,
                matchId = bl.matchId,
                roundIndex = bl.dealRoundIndex,
                variant = bl.config.variant,
                seatOrder = bl.seatOrder,
                dealerPlayerId = localPlayerId,
                verifiedHpkeKeys = keyMap,
                nowLogicalMs = logicalMs,
                sealerHook = hpkeSealerHook,
                random = securityRandom
            ).getOrElse {
                lastErrorFa = "خطا در آماده‌سازی رمزنگاری بازی بلوف: ${it.message ?: it.javaClass.simpleName}"
                return
            }
            val propRes = node.proposeCommand(
                actionId = dealActionId,
                envelope = com.example.game.bluff.BluffWireCodec.encodeToEnvelope(pkg.command),
                originPeerId = localPeerId.value
            )
            if (propRes is ProposalResult.Accepted) {
                dealerBluffEntries[matchKey] = pkg.entriesBySlotRef
                bluffDriver.setDealerEntries(matchKey, pkg.entriesBySlotRef)
                val ownRefs = pkg.command.initialHandSlotRefsByPlayer[localPlayerId].orEmpty().toSet()
                localBluffHandCache[matchKey] = pkg.entriesBySlotRef.filterKeys { it in ownRefs }
            }
            return
        }
        if (bl.isSealedMode && bl.phase == com.example.game.bluff.BluffPhase.CHALLENGE_REVEAL_PENDING) {
            val canReveal = bl.lastBatchPlayerId == localPlayerId || bl.dealerPlayerId == localPlayerId
            if (!canReveal) return
            val sourceMap = dealerBluffEntries[matchKey] ?: localBluffHandCache[matchKey] ?: return
            val entries = bl.lastBatchSlotRefs.mapNotNull { sourceMap[it] }
            if (entries.size != bl.lastBatchSlotRefs.size) return
            val revId = ActionId("bluff-rev-${roomId.value}-m$matchCount-s${bl.sequenceNumber}-actor:${localPlayerId.value}|")
            if (!isPendingOrApplied(revId)) {
                enqueueCommandOnActor(
                    revId,
                    com.example.game.bluff.BluffWireCodec.encodeToEnvelope(
                        BluffCommand.RevealChallengedBatch(entries, logicalMs)
                    )
                )
            }
        }
    }

    private fun nextKahrobaCardFromSecret(secret: KahrobaDealerSecret, tier: Int, seq: Long): Int? {
        secret.assignedBySeq[seq]?.let { return it }
        val order = when (tier) {
            1 -> secret.tier1Order
            2 -> secret.tier2Order
            3 -> secret.tier3Order
            else -> return null
        }
        val idx = secret.nextIdxByTier[tier] ?: 4
        val cardId = order.getOrNull(idx) ?: return null
        secret.nextIdxByTier[tier] = idx + 1
        secret.assignedBySeq[seq] = cardId
        return cardId
    }

    private fun driveKahrobaDealerOnActor(node: RaftNode) {
        if (node.role != RaftRole.LEADER || !node.noOpCommittedInCurrentTerm) return
        val roomId = activeRoomId ?: return
        val sm = stateMachine ?: return
        if (sm.roomState.phase != RoomPhase.IN_MATCH) return
        val kh = sm.activeGameStateAs(KahrobaMatchState::class.java) ?: return
        val matchCount = sm.roomState.completedMatchCount
        val matchKey = "${roomId.value}:m$matchCount"
        val logicalMs = maxOf(kh.lastEventLogicalMs + 1L, clock.nowMs())
        val isPendingOrApplied = { id: ActionId ->
            node.stateMachine.isActionApplied(id) || id in pendingForwards
        }
        if (!kh.isSealedDeckMode && kh.sequenceNumber == 0L) {
            val dealId = ActionId("kh-deal-${roomId.value}-m$matchCount-actor:${localPlayerId.value}|")
            if (matchKey in dealerKahrobaSecrets || isPendingOrApplied(dealId)) return
            val pkg = com.example.game.kahroba.KahrobaDeckDealer.generateAndSealInitialDecks(
                roomId = roomId,
                matchId = kh.matchId,
                variant = kh.variant,
                playerCount = kh.players.size,
                dealerPlayerId = localPlayerId,
                dealerHpkeKey = localHpkePublicKey,
                nowLogicalMs = logicalMs,
                sealerHook = hpkeSealerHook,
                random = securityRandom
            ).getOrElse {
                lastErrorFa = "خطا در آماده‌سازی دسته‌های رمزنگاری‌شده کهربا: ${it.message ?: it.javaClass.simpleName}"
                return
            }
            val propRes = node.proposeCommand(
                actionId = dealId,
                envelope = com.example.game.kahroba.KahrobaWireCodec.encodeToEnvelope(pkg.command),
                originPeerId = localPeerId.value
            )
            if (propRes is ProposalResult.Accepted) {
                dealerKahrobaSecrets[matchKey] = KahrobaDealerSecret(
                    tier1Order = pkg.tier1Order,
                    tier2Order = pkg.tier2Order,
                    tier3Order = pkg.tier3Order,
                    salt = pkg.salt,
                    nextIdxByTier = mutableMapOf(1 to 4, 2 to 4, 3 to 4),
                    assignedBySeq = mutableMapOf()
                )
            }
            return
        }
        if (!kh.isSealedDeckMode || kh.dealerPlayerId != localPlayerId) return
        val secret = dealerKahrobaSecrets[matchKey] ?: return
        val refillTier = kh.pendingRefillTier
        val refillSlot = kh.pendingRefillSlot
        if (refillTier != null && refillSlot != null) {
            val refillId = ActionId("kh-refill-${roomId.value}-m$matchCount-s${kh.sequenceNumber}-actor:${localPlayerId.value}|")
            if (!isPendingOrApplied(refillId)) {
                val cardId = nextKahrobaCardFromSecret(secret, refillTier, kh.sequenceNumber) ?: return
                node.proposeCommand(
                    actionId = refillId,
                    envelope = com.example.game.kahroba.KahrobaWireCodec.encodeToEnvelope(
                        KahrobaCommand.RevealDrawnCard(refillTier, refillSlot, cardId, logicalMs)
                    ),
                    originPeerId = localPeerId.value
                )
            }
            return
        }
        val reserveTarget = kh.pendingBlindReservePlayerId
        val reserveTier = kh.pendingBlindReserveTier
        if (reserveTarget != null && reserveTier != null) {
            val targetKey = if (reserveTarget == localPlayerId || BotPlayerCatalog.isBotPlayerId(reserveTarget)) {
                localHpkePublicKey
            } else {
                verifiedHpkePublicKeys[reserveTarget]
            } ?: return
            val resId = ActionId("kh-bres-${roomId.value}-m$matchCount-s${kh.sequenceNumber}-actor:${localPlayerId.value}|")
            if (!isPendingOrApplied(resId)) {
                val cardId = nextKahrobaCardFromSecret(secret, reserveTier, kh.sequenceNumber) ?: return
                val reserveIdx = kh.sealedBlindReservesByPlayer[reserveTarget].orEmpty().size.toLong()
                val ct = com.example.game.kahroba.KahrobaDeckDealer.sealBlindReserveCard(
                    roomId = roomId,
                    matchId = kh.matchId,
                    tier = reserveTier,
                    seq = reserveIdx,
                    cardId = cardId,
                    recipientPlayerId = reserveTarget,
                    recipientHpkeKey = targetKey,
                    sealerHook = hpkeSealerHook
                ).getOrNull() ?: return
                node.proposeCommand(
                    actionId = resId,
                    envelope = com.example.game.kahroba.KahrobaWireCodec.encodeToEnvelope(
                        KahrobaCommand.RevealBlindReserveSealed(reserveTier, reserveTarget, ct, logicalMs)
                    ),
                    originPeerId = localPeerId.value
                )
            }
            return
        }
        if (kh.phase == com.example.game.kahroba.KahrobaPhase.MATCH_FINISHED && kh.deckIntegrityVerified == null) {
            val verifyId = ActionId("kh-verify-${roomId.value}-m$matchCount-actor:${localPlayerId.value}|")
            if (!isPendingOrApplied(verifyId)) {
                node.proposeCommand(
                    actionId = verifyId,
                    envelope = com.example.game.kahroba.KahrobaWireCodec.encodeToEnvelope(
                        KahrobaCommand.VerifyFullDeckReveal(secret.tier1Order, secret.tier2Order, secret.tier3Order, secret.salt, logicalMs)
                    ),
                    originPeerId = localPeerId.value
                )
            }
        }
    }

    private fun driveBattleshipLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        battleshipDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            completedMatchCount = room.completedMatchCount,
            state = stateMachine?.activeGameStateAs(BattleshipMatchState::class.java),
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            enqueueCommand = ::enqueueCommandOnActor,
            onBotEmoteEvent = ::maybeTriggerBotEmoteOnActor,
            computeScope = actorScope,
            liveContextProvider = {
                val sm = stateMachine
                if (sm == null) Triple(RoomPhase.LOBBY, -1, null) else
                Triple(sm.roomState.phase, sm.roomState.completedMatchCount, sm.activeGameStateAs(BattleshipMatchState::class.java))
            },
            isStillLeaderWithNoOp = {
                !isShutDown.get() && activeRoomId == roomId && raftNode === node &&
                    node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm
            },
            liveNowMsProvider = { clock.nowMs() }
        )
    }

    private fun driveFootballLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        footballDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            completedMatchCount = room.completedMatchCount,
            state = stateMachine?.activeGameStateAs(FootballMatchState::class.java),
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            enqueueCommand = ::enqueueCommandOnActor,
            onBotEmoteEvent = ::maybeTriggerBotEmoteOnActor,
            computeScope = actorScope,
            liveContextProvider = {
                val sm = stateMachine
                if (sm == null) Triple(RoomPhase.LOBBY, -1, null) else
                Triple(sm.roomState.phase, sm.roomState.completedMatchCount, sm.activeGameStateAs(FootballMatchState::class.java))
            },
            isStillLeaderWithNoOp = {
                !isShutDown.get() && activeRoomId == roomId && raftNode === node &&
                    node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm
            },
            liveNowMsProvider = { clock.nowMs() }
        )
    }

    private fun driveBluffLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        bluffDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            completedMatchCount = room.completedMatchCount,
            state = stateMachine?.activeGameStateAs(BluffMatchState::class.java),
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            enqueueCommand = ::enqueueCommandOnActor,
            onBotEmoteEvent = ::maybeTriggerBotEmoteOnActor
        )
    }

    private fun driveTriviaDealerOnActor(node: RaftNode) {
        if (node.role != RaftRole.LEADER || !node.noOpCommittedInCurrentTerm) return
        val roomId = activeRoomId ?: return
        val sm = stateMachine ?: return
        if (sm.roomState.phase != RoomPhase.IN_MATCH) return
        val tr = sm.activeGameStateAs(TriviaMatchState::class.java) ?: return
        val matchCount = sm.roomState.completedMatchCount
        val matchKey = "${roomId.value}:m$matchCount"
        val logicalMs = maxOf(tr.lastEventLogicalMs + 1L, clock.nowMs())
        val isPendingOrApplied = { id: ActionId ->
            node.stateMachine.isActionApplied(id) || id in pendingForwards
        }
        val needInitialCommit = !tr.isSealedMode && tr.sequenceNumber == 0L && tr.currentAnswers.isEmpty()
        val needNextCommit = tr.isSealedMode && tr.currentQuestion == null &&
            (tr.phase == com.example.game.trivia.TriviaPhase.QUESTION_ACTIVE || tr.pendingCategoryForDealer != null)
        if (needInitialCommit || needNextCommit) {
            val qKey = "$matchKey:q${tr.currentQuestionIndex}"
            val sealId = ActionId("trivia-seal-${roomId.value}-m$matchCount-q${tr.currentQuestionIndex}-s${tr.sequenceNumber}-actor:${localPlayerId.value}|")
            if (qKey in dealerTriviaSecrets || isPendingOrApplied(sealId)) return
            val cat = tr.pendingCategoryForDealer
            val bundle = com.example.game.trivia.TriviaQuestionDealer.pickAndSealQuestion(
                roomId = roomId,
                matchId = tr.matchId,
                questionIndex = tr.currentQuestionIndex,
                dealerPlayerId = localPlayerId,
                dealerHpkeKey = localHpkePublicKey,
                category = cat,
                focusCategories = tr.config.focusCategories,
                excludeIds = tr.usedQuestionIds,
                timerDurationSeconds = tr.config.variant.baseTimerSeconds,
                isDoublePoints = com.example.game.trivia.TriviaRulesEngine.isDoublePointsQuestion(
                    tr.config.variant,
                    tr.currentQuestionIndex,
                    tr.totalPlannedQuestions
                ),
                nowLogicalMs = logicalMs,
                sealerHook = hpkeSealerHook,
                random = securityRandom
            ).getOrNull() ?: return
            val propRes = node.proposeCommand(
                actionId = sealId,
                envelope = com.example.game.trivia.TriviaWireCodec.encodeToEnvelope(bundle.command),
                originPeerId = localPeerId.value
            )
            if (propRes is ProposalResult.Accepted) {
                dealerTriviaSecrets[qKey] = bundle
            }
            return
        }
        if (!tr.isSealedMode || tr.dealerPlayerId != localPlayerId) return
        val secret = dealerTriviaSecrets["$matchKey:q${tr.currentQuestionIndex}"] ?: return
        val fiftyTarget = tr.pendingFiftyFiftyPlayers.firstOrNull()
        if (fiftyTarget != null) {
            val ffId = ActionId("trivia-ff-${roomId.value}-m$matchCount-q${tr.currentQuestionIndex}-${fiftyTarget.value}-actor:${localPlayerId.value}|")
            if (!isPendingOrApplied(ffId)) {
                val seedLong = java.nio.ByteBuffer.wrap(securityRandom.nextBytes(8)).long
                val eliminated = com.example.game.trivia.TriviaRulesEngine.computeFiftyFiftyEliminations(
                    correctIndex = secret.fullQuestion.correctIndex,
                    seed = seedLong
                )
                node.proposeCommand(
                    actionId = ffId,
                    envelope = com.example.game.trivia.TriviaWireCodec.encodeToEnvelope(
                        TriviaCommand.RevealFiftyFifty(tr.currentQuestionIndex, fiftyTarget, eliminated, logicalMs)
                    ),
                    originPeerId = localPeerId.value
                )
            }
            return
        }
        if (tr.pendingRevealAfterAnswers) {
            val revId = ActionId("trivia-rev-${roomId.value}-m$matchCount-q${tr.currentQuestionIndex}-s${tr.sequenceNumber}-actor:${localPlayerId.value}|")
            if (!isPendingOrApplied(revId)) {
                node.proposeCommand(
                    actionId = revId,
                    envelope = com.example.game.trivia.TriviaWireCodec.encodeToEnvelope(
                        TriviaCommand.RevealQuestionAnswer(
                            questionIndex = tr.currentQuestionIndex,
                            correctIndex = secret.fullQuestion.correctIndex,
                            funFact = secret.fullQuestion.funFact,
                            salt = secret.salt,
                            nowLogicalMs = logicalMs
                        )
                    ),
                    originPeerId = localPeerId.value
                )
            }
        }
    }

    private fun driveSherYadetNareDealerOnActor(node: RaftNode) {
        if (node.role != RaftRole.LEADER || !node.noOpCommittedInCurrentTerm) return
        val roomId = activeRoomId ?: return
        val sm = stateMachine ?: return
        if (sm.roomState.phase != RoomPhase.IN_MATCH) return
        val syn = sm.activeGameStateAs(SherYadetNareState::class.java) ?: return
        val matchCount = sm.roomState.completedMatchCount
        val matchKey = "${roomId.value}:m$matchCount"
        val logicalMs = maxOf(syn.lastEventLogicalMs + 1L, clock.nowMs())
        val isPendingOrApplied = { id: ActionId ->
            node.stateMachine.isActionApplied(id) || id in pendingForwards
        }
        val needInitial = !syn.isSealedMode && syn.turnHistory.isEmpty() && !syn.usedHintThisTurn && !syn.pendingRevealOutcome
        val needNext = syn.isSealedMode && syn.pendingNextPrompt
        if (needInitial || needNext) {
            val nextTurn = if (needInitial) syn.turnNumber else syn.turnNumber + 1
            val tKey = "$matchKey:t$nextTurn"
            val sealId = ActionId("syn-seal-${roomId.value}-m$matchCount-t$nextTurn")
            if (tKey in dealerSherYadetNareSecrets || isPendingOrApplied(sealId)) return
            val diff = com.example.game.sheryadetnare.SherYadetNareStateMachine.preferredDifficultyForRound(syn.roundNumber)
            val bundle = com.example.game.sheryadetnare.SherYadetNareDealer.selectAndSealPrompt(
                roomId = roomId,
                matchId = syn.matchId,
                turnNumber = nextTurn,
                dealerPlayerId = localPlayerId,
                dealerHpkeKey = localHpkePublicKey,
                enabledCollections = syn.config.enabledCollections,
                preferredDifficulty = diff,
                usedCoupletIds = syn.usedCoupletIds,
                nowLogicalMs = logicalMs,
                sealerHook = hpkeSealerHook,
                random = securityRandom
            ).getOrNull() ?: return
            val propRes = node.proposeCommand(
                actionId = sealId,
                envelope = com.example.game.sheryadetnare.SherYadetNareBinaryCodec.encodeToEnvelope(bundle.command),
                originPeerId = localPeerId.value
            )
            if (propRes is ProposalResult.Accepted) {
                dealerSherYadetNareSecrets[tKey] = bundle
            }
            return
        }
        if (!syn.isSealedMode || syn.dealerPlayerId != localPlayerId) return
        val secret = dealerSherYadetNareSecrets["$matchKey:t${syn.turnNumber}"] ?: return
        if (syn.pendingHintRequest) {
            val hintId = ActionId("syn-hrev-${roomId.value}-m$matchCount-t${syn.turnNumber}")
            if (!isPendingOrApplied(hintId)) {
                val c = secret.fullPrompt.couplet
                val eliminated = if (syn.config.mode == com.example.game.sheryadetnare.SherYadetNareMode.MISSING_WORD_CHOICE) {
                    val wrong = secret.fullPrompt.optionsFa.indices.filter { it != secret.fullPrompt.correctOptionIndex }
                    com.example.game.carddeck.DeckShuffleUtil.shuffle(wrong, securityRandom).take(2).toSet()
                } else {
                    emptySet()
                }
                val hintText = if (syn.config.mode == com.example.game.sheryadetnare.SherYadetNareMode.PARTY_RECITE) c.hintTextFa else ""
                val firstLetter = if (syn.config.mode == com.example.game.sheryadetnare.SherYadetNareMode.PARTY_RECITE) c.firstLetterHintFa else ""
                node.proposeCommand(
                    actionId = hintId,
                    envelope = com.example.game.sheryadetnare.SherYadetNareBinaryCodec.encodeToEnvelope(
                        com.example.game.sheryadetnare.SherYadetNareCommand.RevealHint(
                            turnNumber = syn.turnNumber,
                            eliminatedOptionIndices = eliminated,
                            hintTextFa = hintText,
                            firstLetterFa = firstLetter,
                            nowLogicalMs = logicalMs
                        )
                    ),
                    originPeerId = localPeerId.value
                )
            }
            return
        }
        if (syn.pendingRevealOutcome) {
            val revId = ActionId("syn-rev-${roomId.value}-m$matchCount-t${syn.turnNumber}")
            if (!isPendingOrApplied(revId)) {
                val c = secret.fullPrompt.couplet
                node.proposeCommand(
                    actionId = revId,
                    envelope = com.example.game.sheryadetnare.SherYadetNareBinaryCodec.encodeToEnvelope(
                        com.example.game.sheryadetnare.SherYadetNareCommand.RevealTurnAnswer(
                            turnNumber = syn.turnNumber,
                            coupletId = c.id,
                            missingPhraseFa = c.missingPhraseFa,
                            correctOptionIndex = secret.fullPrompt.correctOptionIndex,
                            hintTextFa = c.hintTextFa,
                            salt = secret.salt,
                            nowLogicalMs = logicalMs
                        )
                    ),
                    originPeerId = localPeerId.value
                )
            }
        }
    }

    private fun driveDabernaDealerOnActor(node: RaftNode) {
        if (node.role != RaftRole.LEADER || !node.noOpCommittedInCurrentTerm) return
        val roomId = activeRoomId ?: return
        val sm = stateMachine ?: return
        if (sm.roomState.phase != RoomPhase.IN_MATCH) return
        val db = sm.activeGameStateAs(DabernaMatchState::class.java) ?: return
        val matchCount = sm.roomState.completedMatchCount
        val matchKey = "${roomId.value}:m$matchCount"
        val logicalMs = maxOf(db.lastEventLogicalMs + 1L, clock.nowMs())
        val isPendingOrApplied = { id: ActionId ->
            node.stateMachine.isActionApplied(id) || id in pendingForwards
        }
        if (!db.isSealedPoolMode && db.drawnNumbers.isEmpty()) {
            val dealId = ActionId("db-seal-${roomId.value}-m$matchCount-actor:${localPlayerId.value}|")
            if (matchKey in dealerDabernaSecrets || isPendingOrApplied(dealId)) return
            val pkg = com.example.game.daberna.DabernaDeckDealer.generateAndSealPool(
                roomId = roomId,
                matchId = db.matchId,
                variant = db.variant,
                dealerPlayerId = localPlayerId,
                dealerHpkeKey = localHpkePublicKey,
                nowLogicalMs = logicalMs,
                sealerHook = hpkeSealerHook,
                random = securityRandom
            ).getOrNull() ?: return
            val propRes = node.proposeCommand(
                actionId = dealId,
                envelope = com.example.game.daberna.DabernaWireCodec.encodeToEnvelope(pkg.command),
                originPeerId = localPeerId.value
            )
            if (propRes is ProposalResult.Accepted) {
                dealerDabernaSecrets[matchKey] = DabernaDealerSecret(pkg.fullDrawOrder, pkg.salt)
            }
            return
        }
        if (!db.isSealedPoolMode || db.dealerPlayerId != localPlayerId) return
        val secret = dealerDabernaSecrets[matchKey] ?: return
        if (db.phase == com.example.game.daberna.DabernaPhase.MATCH_FINISHED && db.poolIntegrityVerified == null) {
            val verifyId = ActionId("db-verify-${roomId.value}-m$matchCount-actor:${localPlayerId.value}|")
            if (!isPendingOrApplied(verifyId)) {
                node.proposeCommand(
                    actionId = verifyId,
                    envelope = com.example.game.daberna.DabernaWireCodec.encodeToEnvelope(
                        DabernaCommand.VerifyDrawPoolReveal(secret.fullOrder, secret.salt, logicalMs)
                    ),
                    originPeerId = localPeerId.value
                )
            }
            return
        }
        if (db.autoDrawEnabled && db.remainingTilesCount > 0 && db.phase != com.example.game.daberna.DabernaPhase.MATCH_FINISHED) {
            val drawIdx = db.drawnNumbers.size
            val drawKey = "db-draw:$matchKey:d$drawIdx"
            val speed = botCoordinator.currentAnimationSpeed()
            val interval = if (drawIdx == 0) 600L else com.example.game.daberna.DabernaBotAi.drawIntervalMs(speed)
            if (!botCoordinator.isTurnReady(drawKey, clock.nowMs()) { interval }) return
            val nextTile = secret.fullOrder.getOrNull(drawIdx) ?: return
            val drawId = ActionId("db-draw-${roomId.value}-m$matchCount-d$drawIdx-actor:${localPlayerId.value}|")
            if (!isPendingOrApplied(drawId)) {
                node.proposeCommand(
                    actionId = drawId,
                    envelope = com.example.game.daberna.DabernaWireCodec.encodeToEnvelope(
                        DabernaCommand.DrawRevealedTile(drawIdx, nextTile, logicalMs)
                    ),
                    originPeerId = localPeerId.value
                )
            }
        }
    }

    private fun driveKhafashiDealerOnActor(node: RaftNode) {
        if (node.role != RaftRole.LEADER || !node.noOpCommittedInCurrentTerm) return
        val roomId = activeRoomId ?: return
        val sm = stateMachine ?: return
        if (sm.roomState.phase != RoomPhase.IN_MATCH) return
        val kh = sm.activeGameStateAs(KhafashiMatchState::class.java) ?: return
        val matchCount = sm.roomState.completedMatchCount
        val matchKey = "${roomId.value}:m$matchCount"
        val logicalMs = maxOf(kh.lastEventLogicalMs + 1L, clock.nowMs())
        val isPendingOrApplied = { id: ActionId ->
            node.stateMachine.isActionApplied(id) || id in pendingForwards
        }
        if (!kh.isSealedDeckMode && kh.phase == com.example.game.khafashi.KhafashiPhase.INITIAL_SWAP_PREVIEW) {
            val dealId = ActionId("khf-seal-${roomId.value}-m$matchCount")
            if (matchKey in dealerKhafashiSecrets || isPendingOrApplied(dealId)) return
            val pkg = com.example.game.khafashi.KhafashiDeckDealer.generateAndSealRuleDeck(
                roomId = roomId,
                matchId = kh.matchId,
                config = kh.config,
                dealerPlayerId = localPlayerId,
                dealerHpkeKey = localHpkePublicKey,
                nowLogicalMs = logicalMs,
                sealerHook = hpkeSealerHook,
                random = securityRandom
            ).getOrNull() ?: return
            val propRes = node.proposeCommand(
                actionId = dealId,
                envelope = com.example.game.khafashi.KhafashiBinaryCodec.encodeToEnvelope(pkg.command),
                originPeerId = localPeerId.value
            )
            if (propRes is ProposalResult.Accepted) {
                dealerKhafashiSecrets[matchKey] = KhafashiDealerSecret(
                    numberOrder = pkg.numberOrder,
                    missionIds = pkg.missionOrder.map { it.id },
                    salt = pkg.salt
                )
            }
            return
        }
        if (!kh.isSealedDeckMode || kh.dealerPlayerId != localPlayerId) return
        val secret = dealerKhafashiSecrets[matchKey] ?: return
        if (kh.pendingRuleUnlock) {
            val unlockOrder = kh.unlockedMissionsCount + 1
            val unlockId = ActionId("khf-rev-${roomId.value}-m$matchCount-u$unlockOrder")
            if (!isPendingOrApplied(unlockId)) {
                val targetNum = secret.numberOrder.getOrNull(unlockOrder + 1) ?: return
                val missionId = secret.missionIds.getOrNull(unlockOrder - 1) ?: return
                node.proposeCommand(
                    actionId = unlockId,
                    envelope = com.example.game.khafashi.KhafashiBinaryCodec.encodeToEnvelope(
                        com.example.game.khafashi.KhafashiCommand.RevealNextRule(unlockOrder, targetNum, missionId, logicalMs)
                    ),
                    originPeerId = localPeerId.value
                )
            }
            return
        }
        if (kh.phase == com.example.game.khafashi.KhafashiPhase.MATCH_FINISHED && kh.deckIntegrityVerified == null) {
            val verifyId = ActionId("khf-verify-${roomId.value}-m$matchCount")
            if (!isPendingOrApplied(verifyId)) {
                node.proposeCommand(
                    actionId = verifyId,
                    envelope = com.example.game.khafashi.KhafashiBinaryCodec.encodeToEnvelope(
                        com.example.game.khafashi.KhafashiCommand.VerifyRuleDeckReveal(secret.numberOrder, secret.missionIds, secret.salt, logicalMs)
                    ),
                    originPeerId = localPeerId.value
                )
            }
        }
    }

    private fun driveSnakesAndLaddersDealerOnActor(node: RaftNode) {
        if (node.role != RaftRole.LEADER || !node.noOpCommittedInCurrentTerm) return
        val roomId = activeRoomId ?: return
        val sm = stateMachine ?: return
        if (sm.roomState.phase != RoomPhase.IN_MATCH) return
        val sl = sm.activeGameStateAs(SnakesAndLaddersState::class.java) ?: return
        val matchCount = sm.roomState.completedMatchCount
        val matchKey = "${roomId.value}:m$matchCount"
        val isPendingOrApplied = { id: ActionId ->
            node.stateMachine.isActionApplied(id) || id in pendingForwards
        }
        if (!sl.isSealedSeedMode && sl.rngStep == 0) {
            val sealId = ActionId("sl-seal-${roomId.value}-m$matchCount")
            if (matchKey in dealerSnakesSeeds || isPendingOrApplied(sealId)) return
            val seedLong = java.nio.ByteBuffer.wrap(securityRandom.nextBytes(8)).long
            val salt = com.example.game.core.HiddenStateCommitHelper.generateSalt(securityRandom)
            val seedBytes = java.nio.ByteBuffer.allocate(8).putLong(seedLong).array()
            val hash = com.example.game.core.HiddenStateCommitHelper.computeScopedCommitment(
                roomId = roomId,
                gameId = com.example.game.snakesandladders.SnakesAndLaddersConstants.GAME_ID,
                matchId = "snakes_and_ladders",
                roundNumber = 1,
                playerId = localPlayerId,
                payload = seedBytes,
                salt = salt
            )
            val propRes = node.proposeCommand(
                actionId = sealId,
                envelope = com.example.game.snakesandladders.SnakesAndLaddersBinaryCodec.encodeToEnvelope(
                    com.example.game.snakesandladders.SnakesAndLaddersCommand.CommitMatchSeed(localPlayerId, hash)
                ),
                originPeerId = localPeerId.value
            )
            if (propRes is ProposalResult.Accepted) {
                dealerSnakesSeeds[matchKey] = seedLong to salt
            }
            return
        }
        if (!sl.isSealedSeedMode || sl.dealerPlayerId != localPlayerId) return
        val secret = dealerSnakesSeeds[matchKey] ?: return
        if (sl.pendingDiceRollPlayerId != null) {
            val revId = ActionId("sl-dice-${roomId.value}-m$matchCount-t${sl.turnNumber}-s${sl.rngStep}")
            if (!isPendingOrApplied(revId)) {
                val dice = com.example.game.snakesandladders.SnakesAndLaddersStateMachine.rollDiceFromSeed(secret.first, sl.rngStep)
                node.proposeCommand(
                    actionId = revId,
                    envelope = com.example.game.snakesandladders.SnakesAndLaddersBinaryCodec.encodeToEnvelope(
                        com.example.game.snakesandladders.SnakesAndLaddersCommand.RevealDiceRoll(
                            actorPlayerId = localPlayerId,
                            expectedTurnNumber = sl.turnNumber,
                            expectedRngStep = sl.rngStep,
                            diceValue = dice
                        )
                    ),
                    originPeerId = localPeerId.value
                )
            }
            return
        }
        if (sl.phase == com.example.game.snakesandladders.SnakesAndLaddersPhase.MATCH_FINISHED && sl.revealedSeedVerified == null) {
            val verifyId = ActionId("sl-verify-${roomId.value}-m$matchCount")
            if (!isPendingOrApplied(verifyId)) {
                node.proposeCommand(
                    actionId = verifyId,
                    envelope = com.example.game.snakesandladders.SnakesAndLaddersBinaryCodec.encodeToEnvelope(
                        com.example.game.snakesandladders.SnakesAndLaddersCommand.VerifyMatchSeedReveal(
                            actorPlayerId = localPlayerId,
                            seedLong = secret.first,
                            salt = secret.second
                        )
                    ),
                    originPeerId = localPeerId.value
                )
            }
        }
    }

    private fun driveTriviaLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        val tr = stateMachine?.activeGameStateAs(TriviaMatchState::class.java)
        val sealedQ = tr?.let { dealerTriviaSecrets["${roomId.value}:m${room.completedMatchCount}:q${it.currentQuestionIndex}"]?.fullQuestion }
        triviaDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            completedMatchCount = room.completedMatchCount,
            state = tr,
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            enqueueCommand = ::enqueueCommandOnActor,
            onBotEmoteEvent = ::maybeTriggerBotEmoteOnActor,
            sealedQuestionForBots = sealedQ
        )
    }

    private fun driveGolYaPoochLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        golYaPoochDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            completedMatchCount = room.completedMatchCount,
            state = stateMachine?.activeGameStateAs(GolYaPoochMatchState::class.java),
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            enqueueCommand = ::enqueueCommandOnActor,
            onBotEmoteEvent = ::maybeTriggerBotEmoteOnActor
        )
    }

    private fun driveDabernaLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        dabernaDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            completedMatchCount = room.completedMatchCount,
            state = stateMachine?.activeGameStateAs(DabernaMatchState::class.java),
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            enqueueCommand = ::enqueueCommandOnActor,
            onBotEmoteEvent = ::maybeTriggerBotEmoteOnActor
        )
    }

    private fun driveKahrobaLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        kahrobaDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            completedMatchCount = room.completedMatchCount,
            state = stateMachine?.activeGameStateAs(KahrobaMatchState::class.java),
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            enqueueCommand = ::enqueueCommandOnActor,
            onBotEmoteEvent = ::maybeTriggerBotEmoteOnActor,
            computeScope = actorScope,
            liveContextProvider = {
                val sm = stateMachine
                if (sm == null) Triple(RoomPhase.LOBBY, -1, null) else
                Triple(sm.roomState.phase, sm.roomState.completedMatchCount, sm.activeGameStateAs(KahrobaMatchState::class.java))
            },
            isStillLeaderWithNoOp = {
                !isShutDown.get() && activeRoomId == roomId && raftNode === node &&
                    node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm
            },
            liveNowMsProvider = { clock.nowMs() }
        )
    }

    private fun driveDastehJoorLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        dastehJoorDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            completedMatchCount = room.completedMatchCount,
            state = stateMachine?.activeGameStateAs(DastehJoorState::class.java),
            localPlayerId = localPlayerId,
            localHpkeKeyPair = localHpkeKeyPair,
            verifiedHpkePublicKeys = verifiedHpkePublicKeys,
            sealerHook = hpkeSealerHook,
            securityRandom = securityRandom,
            isLeader = node.role == RaftRole.LEADER,
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            localAnchoredRemainingMs = timerCoordinator::localAnchoredRemainingMs,
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            proposeCommand = { id, env -> node.proposeCommand(id, env, originPeerId = localPeerId.value) },
            enqueueCommand = ::enqueueCommandOnActor,
            onErrorFa = { lastErrorFa = it },
            onBotEmoteEvent = ::maybeTriggerBotEmoteOnActor
        )
    }

    private fun currentDastehJoorState(): DastehJoorState? {
        val sm = stateMachine ?: return null
        val raw = if (sm.activeGameId != null) {
            sm.activeGameStateAs(DastehJoorState::class.java)
        } else {
            sm.lastCompletedGameStateAs(DastehJoorState::class.java)
        } ?: return null
        return raw.redactedForViewer(localPlayerId)
    }

    private fun driveTakhtehGachiLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        takhtehGachiDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            completedMatchCount = room.completedMatchCount,
            state = stateMachine?.activeGameStateAs(TakhtehGachiState::class.java),
            localPlayerId = localPlayerId,
            localHpkeKeyPair = localHpkeKeyPair,
            verifiedHpkePublicKeys = verifiedHpkePublicKeys,
            sealerHook = hpkeSealerHook,
            securityRandom = securityRandom,
            isLeader = node.role == RaftRole.LEADER,
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            localAnchoredRemainingMs = timerCoordinator::localAnchoredRemainingMs,
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            proposeCommand = { id, env -> node.proposeCommand(id, env, originPeerId = localPeerId.value) },
            enqueueCommand = ::enqueueCommandOnActor,
            onErrorFa = { lastErrorFa = it }
        )
    }

    private fun currentTakhtehGachiState(): TakhtehGachiState? {
        val sm = stateMachine ?: return null
        val raw = if (sm.activeGameId != null) {
            sm.activeGameStateAs(TakhtehGachiState::class.java)
        } else {
            sm.lastCompletedGameStateAs(TakhtehGachiState::class.java)
        } ?: return null
        return raw.redactedForViewer(localPlayerId)
    }

    private fun driveChaharBargLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        chaharBargDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            state = stateMachine?.activeGameStateAs(ChaharBargMatchState::class.java),
            localPlayerId = localPlayerId,
            localHpkeKeyPair = localHpkeKeyPair,
            verifiedHpkePublicKeys = verifiedHpkePublicKeys,
            sealerHook = hpkeSealerHook,
            securityRandom = securityRandom,
            isLeader = node.role == RaftRole.LEADER,
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            proposeCommand = { id, env -> node.proposeCommand(id, env, originPeerId = localPeerId.value) },
            enqueueCommand = ::enqueueCommandOnActor,
            onErrorFa = { lastErrorFa = it },
            onBotEmoteEvent = ::maybeTriggerBotEmoteOnActor
        )
    }

    private fun driveHokmLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        hokmDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            state = stateMachine?.activeGameStateAs(HokmMatchState::class.java),
            localPlayerId = localPlayerId,
            localHpkeKeyPair = localHpkeKeyPair,
            verifiedHpkePublicKeys = verifiedHpkePublicKeys,
            sealerHook = hpkeSealerHook,
            securityRandom = securityRandom,
            isLeader = node.role == RaftRole.LEADER,
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            proposeCommand = { id, env -> node.proposeCommand(id, env, originPeerId = localPeerId.value) },
            enqueueCommand = ::enqueueCommandOnActor,
            onErrorFa = { lastErrorFa = it },
            onBotEmoteEvent = ::maybeTriggerBotEmoteOnActor
        )
    }

    private fun driveBotLobbyAndGovernanceOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        if (room.phase == RoomPhase.UNINITIALIZED || room.phase == RoomPhase.CLOSED) return

        val nowMs = clock.nowMs()
        // همگام‌سازی آواتار و کلید HPKE ربات‌های حاضر در اتاق
        val botsInRoom = room.activeParticipants.filter { BotPlayerCatalog.isBotPlayerId(it.playerId) }
        for (botParticipant in botsInRoom) {
            BotPlayerCatalog.avatarTokenFor(botParticipant.playerId)?.let { token ->
                peerAvatarTokens.putIfAbsent(botParticipant.playerId, token)
            }
            if (node.role == RaftRole.LEADER) {
                verifiedHpkePublicKeys[botParticipant.playerId] = localHpkePublicKey
            }
        }

        if (node.role != RaftRole.LEADER || !node.noOpCommittedInCurrentTerm) return

        // افزودن خودکار ربات‌ها در حالت بازی تک‌نفره
        val solo = pendingSoloSetup
        if (solo != null && !solo.autoStarted && room.phase == RoomPhase.LOBBY) {
            if (botsInRoom.size < solo.targetBotCount) {
                val nextBot = BotPlayerCatalog.nextAvailableBot(room.participants.keys)
                if (nextBot != null) {
                    val key = "solo-join:${nextBot.playerId.value}"
                    if (nowMs - (lastBotGovProposedMs[key] ?: 0L) >= 500L) {
                        peerAvatarTokens[nextBot.playerId] = nextBot.avatarToken
                        verifiedHpkePublicKeys[nextBot.playerId] = localHpkePublicKey
                        val joinId = nextActionId("solo-bot-join")
                        lastBotGovProposedMs[key] = nowMs
                        enqueueCommandOnActor(
                            joinId,
                            RoomGovernanceCodec.encodeToEnvelope(
                                RoomGovernanceCommand.JoinRoom(
                                    playerId = nextBot.playerId,
                                    nodeId = nextBot.nodeId,
                                    displayName = nextBot.displayNameFa
                                )
                            )
                        )
                        return
                    }
                }
            }
        }

        // آماده نگه‌داشتن خودکار ربات‌ها در لابی
        if (room.phase == RoomPhase.LOBBY) {
            for (botParticipant in botsInRoom) {
                if (!botParticipant.isReady) {
                    val key = "ready:${botParticipant.playerId.value}"
                    if (nowMs - (lastBotGovProposedMs[key] ?: 0L) >= 500L) {
                        val readyId = nextActionId("bot-ready")
                        lastBotGovProposedMs[key] = nowMs
                        enqueueCommandOnActor(
                            readyId,
                            RoomGovernanceCodec.encodeToEnvelope(
                                RoomGovernanceCommand.SetPlayerReady(
                                    playerId = botParticipant.playerId,
                                    ready = true
                                )
                            )
                        )
                        return
                    }
                }
            }

            if (solo != null && !solo.autoStarted && room.activeParticipants.size >= 1 + solo.targetBotCount) {
                val localParticipant = room.participants[localPlayerId]
                if (localParticipant != null && localParticipant.isActive && !localParticipant.isReady) {
                    val key = "solo-self-ready:${room.completedMatchCount}"
                    if (nowMs - (lastBotGovProposedMs[key] ?: 0L) >= 500L) {
                        lastBotGovProposedMs[key] = nowMs
                        enqueueCommandOnActor(
                            nextActionId("solo-self-ready"),
                            RoomGovernanceCodec.encodeToEnvelope(
                                RoomGovernanceCommand.SetPlayerReady(
                                    playerId = localPlayerId,
                                    ready = true
                                )
                            )
                        )
                        return
                    }
                }
                if (room.readyLockState == ReadyLockState.LOCKED && room.activeParticipants.all { it.isReady }) {
                    val key = "solo-start:${room.completedMatchCount}"
                    if (nowMs - (lastBotGovProposedMs[key] ?: 0L) >= 500L) {
                        lastBotGovProposedMs[key] = nowMs
                        enqueueCommandOnActor(
                            nextActionId("solo-start"),
                            RoomGovernanceCodec.encodeToEnvelope(
                                RoomGovernanceCommand.StartMatch(actorPlayerId = localPlayerId)
                            )
                        )
                        solo.autoStarted = true
                    }
                }
            }
        }

        // همراهی ربات‌ها در رأی‌گیری پایان زودهنگام (در صورت باز شدن رأی‌گیری)
        val openVote = room.activeVote?.takeIf { it.isOpen }
        if (room.phase == RoomPhase.IN_MATCH && openVote != null) {
            for (botParticipant in botsInRoom) {
                if (botParticipant.playerId in openVote.eligibleVoters &&
                    botParticipant.playerId !in openVote.votes
                ) {
                    val voteActionId = ActionId("bot-vote-${openVote.voteId}-${botParticipant.playerId.value}")
                    if (!node.stateMachine.isActionApplied(voteActionId) && voteActionId !in pendingForwards) {
                        enqueueCommandOnActor(
                            voteActionId,
                            RoomGovernanceCodec.encodeToEnvelope(
                                RoomGovernanceCommand.CastEarlyTerminationVote(
                                    voteId = openVote.voteId,
                                    voterPlayerId = botParticipant.playerId,
                                    approve = true,
                                    nowLogicalMs = nowMs
                                )
                            )
                        )
                    }
                }
            }
        }
    }

    private fun currentHaftKhabisState(): HaftKhabisMatchState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(HaftKhabisMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(HaftKhabisMatchState::class.java)
        }
    }

    private fun currentChaharBargState(): ChaharBargMatchState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(ChaharBargMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(ChaharBargMatchState::class.java)
        }
    }

    private fun driveMenschLifecycleOnActor(node: RaftNode) {
        val roomId = activeRoomId ?: return
        val room = stateMachine?.roomState ?: return
        menschDriver.drive(
            roomId = roomId,
            roomPhase = room.phase,
            completedMatchCount = room.completedMatchCount,
            state = stateMachine?.activeGameStateAs(MenschMatchState::class.java),
            isLeaderWithCommittedNoOp = node.role == RaftRole.LEADER && node.noOpCommittedInCurrentTerm,
            nowMs = clock.nowMs(),
            isActionPendingOrApplied = { actionId ->
                node.stateMachine.isActionApplied(actionId) || actionId in pendingForwards
            },
            enqueueCommand = ::enqueueCommandOnActor,
            onBotEmoteEvent = ::maybeTriggerBotEmoteOnActor
        )
    }

    private fun currentHokmState(): HokmMatchState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(HokmMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(HokmMatchState::class.java)
        }
    }

    private fun currentKhafashiState(): KhafashiMatchState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(KhafashiMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(KhafashiMatchState::class.java)
        }
    }

    private fun currentYogiState(): YogiMatchState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(YogiMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(YogiMatchState::class.java)
        }
    }

    private fun currentMenschState(): MenschMatchState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(MenschMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(MenschMatchState::class.java)
        }
    }

    private fun currentMafiaState(): MafiaMatchState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(MafiaMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(MafiaMatchState::class.java)
        }
    }

    private fun currentPantomimeState(): PantomimeState? {
        val sm = stateMachine ?: return null
        val pm = if (sm.activeGameId != null) {
            sm.activeGameStateAs(PantomimeState::class.java)
        } else {
            sm.lastCompletedGameStateAs(PantomimeState::class.java)
        } ?: return null
        if (pm.isSealedWordMode &&
            pm.currentWord == null &&
            pm.activeActorPlayerId == localPlayerId &&
            pm.sealedWordForActor.isNotEmpty()
        ) {
            val roomId = sm.roomState.roomId ?: return pm
            val opened = com.example.game.pantomime.PantomimeWordSealer.openWordForActor(
                roomId = roomId,
                state = pm,
                actorPlayerId = localPlayerId,
                actorHpkeKeyPair = localHpkeKeyPair
            ).getOrNull()
            if (opened != null) {
                return pm.copy(currentWord = opened.first)
            }
        }
        return pm
    }

    private fun currentSnakesAndLaddersState(): SnakesAndLaddersState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(SnakesAndLaddersState::class.java)
        } else {
            sm.lastCompletedGameStateAs(SnakesAndLaddersState::class.java)
        }
    }

    private fun currentSherYadetNareState(): SherYadetNareState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(SherYadetNareState::class.java)
        } else {
            sm.lastCompletedGameStateAs(SherYadetNareState::class.java)
        }
    }

    private fun currentTajerShahrState(): TajerShahrState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(TajerShahrState::class.java)
        } else {
            sm.lastCompletedGameStateAs(TajerShahrState::class.java)
        }
    }

    private fun currentChessState(): ChessMatchState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(ChessMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(ChessMatchState::class.java)
        }
    }

    private fun currentBattleshipState(): BattleshipMatchState? {
        val sm = stateMachine ?: return null
        val raw = if (sm.activeGameId != null) {
            sm.activeGameStateAs(BattleshipMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(BattleshipMatchState::class.java)
        } ?: return null
        val redacted = raw.redactedForViewer(localPlayerId)
        val matchKey = activeMatchSecretKey() ?: return redacted
        val ownShips = localBattleshipFleets["$matchKey:${localPlayerId.value}"]?.first ?: return redacted
        val ownBoard = redacted.boardOf(localPlayerId)
        return if (ownBoard.ships.isEmpty() && ownShips.isNotEmpty() && redacted.isParticipant(localPlayerId)) {
            redacted.copy(boards = redacted.boards + (localPlayerId to ownBoard.copy(ships = ownShips)))
        } else {
            redacted
        }
    }

    private fun currentFootballState(): FootballMatchState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(FootballMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(FootballMatchState::class.java)
        }
    }

    private fun currentBluffState(): BluffMatchState? {
        val sm = stateMachine ?: return null
        val raw = if (sm.activeGameId != null) {
            sm.activeGameStateAs(BluffMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(BluffMatchState::class.java)
        } ?: return null
        val roomId = sm.roomState.roomId
        val withLocalHand = if (raw.isSealedMode && roomId != null) {
            val matchCount = sm.roomState.completedMatchCount
            val entriesMap = getOrOpenLocalBluffEntriesOnActor(roomId, matchCount, raw)
            if (entriesMap != null) {
                val localCards = raw.handSlotRefsByPlayer[localPlayerId].orEmpty().mapNotNull { ref ->
                    entriesMap[ref]?.let { com.example.game.carddeck.StandardPlayingCard.fromCode(it.cardCode) }
                }
                raw.copy(hands = mapOf(localPlayerId to localCards))
            } else {
                raw
            }
        } else {
            raw
        }
        // Strict anti-leak confidentiality: strip opponents' hands & face-down center pile cards
        return withLocalHand.redactedForViewer(localPlayerId)
    }

    private fun currentTriviaState(): TriviaMatchState? {
        val sm = stateMachine ?: return null
        val raw = if (sm.activeGameId != null) {
            sm.activeGameStateAs(TriviaMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(TriviaMatchState::class.java)
        }
        return raw?.redactedForViewer(localPlayerId)
    }

    private fun currentGolYaPoochState(): GolYaPoochMatchState? {
        val sm = stateMachine ?: return null
        val raw = if (sm.activeGameId != null) {
            sm.activeGameStateAs(GolYaPoochMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(GolYaPoochMatchState::class.java)
        } ?: return null
        // Strict anti-leak confidentiality: never expose hiddenGolHandIndex to guesser before reveal!
        val redacted = raw.redactedForViewer(localPlayerId)
        val matchKey = activeMatchSecretKey() ?: return redacted
        val secret = localGolYaPoochChoices["$matchKey:r${redacted.roundNumber}"] ?: return redacted
        return if (redacted.hiddenGolHandIndex == null && redacted.isOnHidingSide(localPlayerId)) {
            redacted.copy(
                hiddenGolHandIndex = secret.first,
                hidingHands = redacted.hidingHands.map { h ->
                    h.copy(revealedContainsGol = h.handIndex == secret.first)
                }
            )
        } else {
            redacted
        }
    }

    private fun currentDabernaState(): DabernaMatchState? {
        val sm = stateMachine ?: return null
        return if (sm.activeGameId != null) {
            sm.activeGameStateAs(DabernaMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(DabernaMatchState::class.java)
        }
    }

    private fun currentKahrobaState(): KahrobaMatchState? {
        val sm = stateMachine ?: return null
        val raw = if (sm.activeGameId != null) {
            sm.activeGameStateAs(KahrobaMatchState::class.java)
        } else {
            sm.lastCompletedGameStateAs(KahrobaMatchState::class.java)
        } ?: return null
        val redacted = raw.redactedForViewer(localPlayerId)
        val roomId = sm.roomState.roomId ?: return redacted
        if (!redacted.isSealedDeckMode) return redacted
        val ciphertexts = redacted.sealedBlindReservesByPlayer[localPlayerId].orEmpty()
        if (ciphertexts.isEmpty()) return redacted
        val matchKey = activeMatchSecretKey() ?: return redacted
        val updatedPlayers = redacted.players.map { p ->
            if (p.playerId != localPlayerId) {
                p
            } else {
                var blindIdx = 0
                val openedReserved = p.reservedCards.map { rc ->
                    if (!rc.isBlindReserved) {
                        rc
                    } else {
                        val ct = ciphertexts.getOrNull(blindIdx)
                        val curIdx = blindIdx++
                        if (ct == null) {
                            rc
                        } else {
                            val cacheKey = "$matchKey:r$curIdx"
                            val cardId = localKahrobaBlindCache[cacheKey] ?: com.example.game.kahroba.KahrobaDeckDealer.openBlindReserveCard(
                                roomId = roomId,
                                matchId = redacted.matchId,
                                tier = rc.tier,
                                seq = curIdx.toLong(),
                                recipientPlayerId = localPlayerId,
                                ciphertext = ct,
                                recipientKeyPair = localHpkeKeyPair,
                                sealerHook = hpkeSealerHook
                            ).getOrNull()?.also { localKahrobaBlindCache[cacheKey] = it }
                            val realCard = cardId?.let { com.example.game.kahroba.KahrobaDeckCatalog.cardsById[it] }
                            if (realCard != null) rc.copy(card = realCard) else rc
                        }
                    }
                }
                p.copy(reservedCards = openedReserved)
            }
        }
        return redacted.copy(players = updatedPlayers)
    }

    private fun nextActionId(prefix: String): ActionId =
        ActionId("$prefix-${localPeerId.value.take(20)}-${actionSeq.incrementAndGet()}")

    private fun emitMonotonicClockIfDue(nowMs: Long) {
        if (lastUiClockEmitMs == Long.MIN_VALUE || nowMs < lastUiClockEmitMs || (nowMs - lastUiClockEmitMs) >= UI_CLOCK_EMIT_INTERVAL_MS) {
            lastUiClockEmitMs = nowMs
            _monotonicClockMs.value = nowMs
        }
    }

    private fun publishSnapshot() {
        val nowMs = clock.nowMs()
        emitMonotonicClockIfDue(nowMs)
        _uiState.value = buildUiSnapshot(nowMs)
    }

    /**
     * Publishes a new [LiveSessionUiSnapshot] only when actual session/game/roster/social/security
     * state changed, preventing 40Hz snapshot churn from clock-only idle ticks.
     */
    private fun publishSnapshotIfStateChanged(nowMs: Long) {
        val prev = _uiState.value
        val candidate = buildUiSnapshot(nowMs)
        val normalizedCandidate = candidate.copy(
            currentMonotonicMs = prev.currentMonotonicMs,
            syncedTimerRemainingMsByKey = prev.syncedTimerRemainingMsByKey
        )
        if (normalizedCandidate != prev) {
            _uiState.value = candidate
        }
    }

    private fun buildUiSnapshot(nowMs: Long = clock.nowMs()): LiveSessionUiSnapshot {
        return SessionSnapshotBuilder.build(
            SessionSnapshotInput(
                phase = phase,
                transportKind = transport.kind,
                roomId = activeRoomId,
                localPeerId = localPeerId,
                localPlayerId = localPlayerId,
                localDisplayName = localDisplayName,
                localAvatarToken = localAvatarToken,
                participantAvatars = peerAvatarTokens.toMap(),
                chatMessages = socialManager.chatMessages(),
                activeReactions = socialManager.activeReactions(),
                activeEmotes = socialManager.activeEmotes(),
                listeningEndpoint = listeningEndpoint,
                compactJoinCode = compactJoinCode,
                discoveredRooms = discoveredRoomsMap.values.toList(),
                rawPendingSasVerifications = securityManager.pendingSasVerifications(),
                peerNames = peerNames.toMap(),
                verifiedPeerConnections = securityManager.verifiedPeerConnections(),
                knownPeerEndpoints = knownPeerEndpoints.toMap(),
                roomState = stateMachine?.roomState ?: RoomState(),
                activeGameId = stateMachine?.activeGameId,
                activeEsmFamilState = currentEsmFamilState(),
                activeDotsAndBoxesState = currentDotsAndBoxesState(),
                activeSpyState = currentSpyState(),
                localSpyRoleCard = spyDriver.localRoleCard(),
                activeCodenamesState = currentCodenamesState(),
                localCodenamesKeycard = codenamesDriver.localKeycard(),
                activeUnoState = currentUnoState(),
                localUnoHand = unoDriver.localHand(),
                activeHaftKhabisState = currentHaftKhabisState(),
                localHaftKhabisHand = haftKhabisDriver.localHand(),
                activeChaharBargState = currentChaharBargState(),
                localChaharBargHand = chaharBargDriver.localHand(),
                activeHokmState = currentHokmState(),
                localHokmHand = hokmDriver.localHand(),
                activeKhafashiState = currentKhafashiState(),
                activeYogiState = currentYogiState(),
                activeMenschState = currentMenschState(),
                activeMafiaState = currentMafiaState(),
                localMafiaRoleCard = mafiaDriver.localRoleCard(),
                localMafiaDetectiveReports = mafiaDriver.localDetectiveReports(),
                activePantomimeState = currentPantomimeState(),
                activeSnakesAndLaddersState = currentSnakesAndLaddersState(),
                activeSherYadetNareState = currentSherYadetNareState(),
                activeTajerShahrState = currentTajerShahrState(),
                activeChessState = currentChessState(),
                activeBattleshipState = currentBattleshipState(),
                activeFootballState = currentFootballState(),
                activeBluffState = currentBluffState(),
                activeTriviaState = currentTriviaState(),
                activeGolYaPoochState = currentGolYaPoochState(),
                activeDabernaState = currentDabernaState(),
                activeKahrobaState = currentKahrobaState(),
                activeDastehJoorState = currentDastehJoorState(),
                localDastehJoorHand = dastehJoorDriver.localHand(),
                activeTakhtehGachiState = currentTakhtehGachiState(),
                localTakhtehGachiChoices = takhtehGachiDriver.localChoices(),
                localTakhtehGachiActiveWord = takhtehGachiDriver.localActiveWord(),
                localTakhtehGachiLiveStroke = takhtehGachiDriver.localLiveStroke(),
                localTakhtehGachiCloseHintSeq = takhtehGachiDriver.closeHintSeq(),
                verifiedHpkeKeyCount = verifiedHpkePublicKeys.size,
                localDraftSnapshot = localDraftController.snapshot(),
                technicalRaftLeaderId = raftNode?.leaderId,
                localRaftRole = raftNode?.role,
                lastErrorFa = lastErrorFa,
                lastSecurityAlert = lastSecurityAlert,
                currentMonotonicMs = nowMs,
                syncedTimerRemainingMsByKey = computeSyncedTimersSnapshotOnActor(nowMs),
                securityManagerRejectionsCount = securityManager.securityRejectionsCount,
                extraSecurityRejectionsCount = extraSecurityRejectionsCount,
                successfulReconnectionsCount = successfulReconnections,
                isSoloAiSession = isSoloAiSession || pendingSoloSetup != null
            )
        )
    }

    private suspend fun <T> onActor(block: suspend () -> T): T =
        onActorInternal(allowDuringShutdown = false, block = block)

    private suspend fun <T> onActorForShutdown(block: suspend () -> T): T =
        onActorInternal(allowDuringShutdown = true, block = block)

    private suspend fun <T> onActorInternal(
        allowDuringShutdown: Boolean,
        block: suspend () -> T
    ): T {
        if ((!allowDuringShutdown && isShutDown.get()) || !actorScope.isActive) {
            throw CancellationException("LiveSessionRuntimeController actor is shut down")
        }
        val deferred = CompletableDeferred<T>()
        val job = actorScope.launch {
            if (!allowDuringShutdown && isShutDown.get()) {
                deferred.completeExceptionally(
                    CancellationException("LiveSessionRuntimeController actor is shut down")
                )
                return@launch
            }
            try {
                deferred.complete(block())
            } catch (t: Throwable) {
                deferred.completeExceptionally(t)
            }
        }
        job.invokeOnCompletion { cause ->
            if (!deferred.isCompleted) {
                deferred.completeExceptionally(
                    cause ?: CancellationException("LiveSessionRuntimeController actor cancelled")
                )
            }
        }
        return deferred.await()
    }

    private companion object {
        const val MAX_SEEN_SOCIAL_EVENT_IDS = 256
        const val UI_CLOCK_EMIT_INTERVAL_MS = 150L
    }
}
