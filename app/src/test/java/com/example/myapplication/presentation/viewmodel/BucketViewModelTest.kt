package com.example.myapplication.presentation.viewmodel

import com.example.domain.event.AuthEventBus
import com.example.domain.exception.NetworkConnectionException
import com.example.domain.exception.SessionExpiredDomainException
import com.example.domain.model.Bucket
import com.example.domain.model.BucketStatus
import com.example.domain.model.Load
import com.example.domain.model.LoadStatus
import com.example.domain.usecase.CloseBucketUseCase
import com.example.domain.usecase.GetBucketListUseCase
import com.example.domain.usecase.GetLoadByIdUseCase
import com.example.domain.usecase.OpenBucketUseCase
import com.example.domain.util.CustomResult
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit-тесты [BucketViewModel]: маппинг результатов опроса в [BucketUiState],
 * команды разгрузки (Snackbar-события, защита от двойного тапа),
 * карточка заявки и сброс состояния при выходе из системы.
 *
 * Поллер работает на виртуальном времени (StandardTestDispatcher): каждый
 * шаг сценария проматывает 60 виртуальных секунд — заведомо больше любого
 * интервала опроса. Ответ между шагами фиксирован, поэтому лишние циклы
 * безвредны: дедупликация поллера гасит повторы.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BucketViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var getBucketList: GetBucketListUseCase
    private lateinit var getLoadById: GetLoadByIdUseCase
    private lateinit var openBucket: OpenBucketUseCase
    private lateinit var closeBucket: CloseBucketUseCase
    private lateinit var authBus: AuthEventBus

    /** Шина logout: тест сам отправляет событие выхода. */
    private val logoutFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Текущий «ответ сервера», меняется между шагами сценария. */
    private var bucketResponse: CustomResult<List<Bucket>> = CustomResult.Success(emptyList())

    /** Счётчик обращений поллера к use-case (проверка остановки опроса). */
    private var fetchCount = 0

    private var vm: BucketViewModel? = null

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        getBucketList = mockk()
        getLoadById = mockk()
        openBucket = mockk()
        closeBucket = mockk()
        authBus = mockk()
        coEvery { getBucketList() } coAnswers { fetchCount++; bucketResponse }
        coEvery { getLoadById(any()) } coAnswers { CustomResult.Success(load(9_007L)) }
        coEvery { openBucket(any()) } returns CustomResult.Success(Unit)
        coEvery { closeBucket(any()) } returns CustomResult.Success(Unit)
        every { authBus.logoutEvents } returns logoutFlow
    }

    @After
    fun tearDown() {
        // Останавливаем поллер даже при упавшем ассерте, чтобы виртуальное
        // время не осталось с бесконечными delay-задачами.
        vm?.stopMonitoring()
        Dispatchers.resetMain()
    }

    /** Первый успешный опрос переводит экран в Success со списком телег. */
    @Test
    fun firstPoll_success_showsList() = runTest {
        bucketResponse = CustomResult.Success(listOf(bucket(7)))
        val model = createViewModel()

        model.startMonitoring()
        advanceTimeBy(60_000L); runCurrent()

        val state = model.uiState.value as BucketUiState.Success
        assertEquals(7, state.bucketList.single().id)
    }

    /** Ошибка сети при первой загрузке: экран ошибки с флагом isNetworkError. */
    @Test
    fun networkError_onFirstLoad_showsErrorWithNetworkFlag() = runTest {
        bucketResponse = CustomResult.Error(NetworkConnectionException())
        val model = createViewModel()

        model.startMonitoring()
        advanceTimeBy(60_000L); runCurrent()

        val state = model.uiState.value as BucketUiState.Error
        assertTrue("Должен быть выставлен флаг сетевой ошибки", state.isNetworkError)
        assertEquals("Нет соединения с интернетом", state.message)
    }

    /** Ошибка сети после успешной загрузки не затирает уже показанный список. */
    @Test
    fun networkError_afterSuccess_keepsData() = runTest {
        bucketResponse = CustomResult.Success(listOf(bucket(7)))
        val model = createViewModel()
        model.startMonitoring()
        advanceTimeBy(60_000L); runCurrent()

        bucketResponse = CustomResult.Error(NetworkConnectionException())
        advanceTimeBy(60_000L); runCurrent()

        val state = model.uiState.value as BucketUiState.Success
        assertEquals(7, state.bucketList.single().id)
    }

    /** Истёкшая сессия — фатальная ошибка: опрос прекращается навсегда. */
    @Test
    fun sessionExpired_stopsPolling() = runTest {
        val model = createViewModel()
        model.startMonitoring()
        advanceTimeBy(60_000L); runCurrent()

        bucketResponse = CustomResult.Error(SessionExpiredDomainException())
        advanceTimeBy(120_000L); runCurrent()
        val afterFatal = fetchCount

        advanceTimeBy(120_000L); runCurrent()
        assertEquals("После фатальной ошибки запросы прекращаются", afterFatal, fetchCount)
    }

    /** Успешная команда: Snackbar-событие + тихое обновление списка. */
    @Test
    fun openBucket_success_emitsMessage_andRefreshesList() = runTest {
        bucketResponse = CustomResult.Success(listOf(bucket(7, isFull = true)))
        val model = createViewModel()
        val events = collectEvents(model)
        model.loadBucketList(); runCurrent()

        bucketResponse = CustomResult.Success(listOf(bucket(7, isFull = false)))
        model.openBucket(7); runCurrent()

        assertEquals(1, events.size)
        val event = events.first() as BucketEvent.ShowMessage
        assertFalse(event.isError)
        assertTrue(event.message.contains("Бетоновоз 7"))
        val state = model.uiState.value as BucketUiState.Success
        assertFalse("Список должен обновиться после команды", state.bucketList.single().isFull)
        assertTrue(model.actionsInProgress.value.isEmpty())
    }

    /** Ошибка команды: Snackbar-событие с флагом ошибки, список не трогается. */
    @Test
    fun openBucket_error_emitsErrorMessage() = runTest {
        coEvery { openBucket(any()) } returns CustomResult.Error(NetworkConnectionException())
        val model = createViewModel()
        val events = collectEvents(model)

        model.openBucket(7); runCurrent()

        val event = events.first() as BucketEvent.ShowMessage
        assertTrue(event.isError)
        assertTrue(event.message.contains("Нет соединения с интернетом"))
        assertTrue(model.actionsInProgress.value.isEmpty())
    }

    /** Двойной тап: пока команда выполняется, повторный вызов игнорируется. */
    @Test
    fun openBucket_doubleTap_ignoredWhileInFlight() = runTest {
        val gate = CompletableDeferred<Unit>()
        coEvery { openBucket(7) } coAnswers { gate.await(); CustomResult.Success(Unit) }
        val model = createViewModel()

        model.openBucket(7); runCurrent()
        assertTrue(7 in model.actionsInProgress.value)

        model.openBucket(7); runCurrent()
        coVerify(exactly = 1) { openBucket(7) }

        gate.complete(Unit); runCurrent()
        assertFalse("После завершения команды блокировка снимается", 7 in model.actionsInProgress.value)
    }

    /** Код 0 — «нет активной заявки»: карточка не открывается. */
    @Test
    fun openLoadCard_zeroId_ignored() = runTest {
        val model = createViewModel()

        model.openLoadCard(0L); runCurrent()

        assertEquals(LoadCardUiState.Hidden, model.loadCardState.value)
    }

    /** Успешная загрузка заявки: карточка в состоянии Success. */
    @Test
    fun openLoadCard_success_showsLoad() = runTest {
        val model = createViewModel()

        model.openLoadCard(9_007L); runCurrent()

        val state = model.loadCardState.value as LoadCardUiState.Success
        assertEquals(9_007L, state.load.id)
    }

    /** Ошибка загрузки заявки: карточка хранит loadId для retry. */
    @Test
    fun openLoadCard_error_keepsLoadIdForRetry() = runTest {
        coEvery { getLoadById(any()) } returns CustomResult.Error(NetworkConnectionException())
        val model = createViewModel()

        model.openLoadCard(9_007L); runCurrent()

        val state = model.loadCardState.value as LoadCardUiState.Error
        assertEquals(9_007L, state.loadId)
        assertEquals("Нет соединения с интернетом", state.message)
    }

    /** Logout: поллер остановлен, список сброшен в Loading, карточка закрыта. */
    @Test
    fun logout_resetsStateAndClosesCard() = runTest {
        bucketResponse = CustomResult.Success(listOf(bucket(7)))
        val model = createViewModel()
        model.startMonitoring()
        advanceTimeBy(60_000L); runCurrent()
        model.openLoadCard(9_007L); runCurrent()

        logoutFlow.tryEmit(Unit); runCurrent()

        assertEquals(BucketUiState.Loading, model.uiState.value)
        assertEquals(LoadCardUiState.Hidden, model.loadCardState.value)
    }

    /** Создаёт ViewModel с подменёнными зависимостями и запоминает её для tearDown. */
    private fun createViewModel(): BucketViewModel =
        BucketViewModel(getBucketList, getLoadById, openBucket, closeBucket, authBus)
            .also { vm = it }

    /** Собирает одноразовые события в список на фоне тестового планировщика. */
    private fun TestScope.collectEvents(model: BucketViewModel): MutableList<BucketEvent> {
        val events = mutableListOf<BucketEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.events.toList(events) }
        return events
    }

    /** Фабрика телеги (единое место подгонки под конструктор модели). */
    private fun bucket(id: Int, isFull: Boolean = true): Bucket = Bucket(
        id = id,
        name = "Бетоновоз $id",
        zoneNumber = 1,
        isFull = isFull,
        statuses = setOf(BucketStatus.MOVING),
        loadId = 9_000L + id,
        dstZone = 2,
        loadDate = null,
        arrivalDate = null,
        departDate = null
    )

    /** Фабрика заявки (минимально заполненная модель для карточки). */
    private fun load(id: Long): Load = Load(
        id = id,
        date = null,
        documentNum = null,
        queueNum = null,
        status = LoadStatus.IN_QUEUE,
        statusName = "В очереди",
        arrivalDate = null,
        departDate = null,
        transport = null,
        terminal = null,
        product = null,
        quality = 0f,
        creator = null,
        operator = null,
        accuracyMode = null,
        department = null
    )
}