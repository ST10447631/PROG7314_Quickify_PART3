package com.quickify.app

import com.quickify.app.data.LifecycleOutcome
import com.quickify.app.data.LifecycleRepository
import com.quickify.app.data.LoadError
import com.quickify.app.data.ProviderJobRepository
import com.quickify.app.ui.common.RequestStatus
import com.quickify.app.ui.provider.jobs.JobActionState
import com.quickify.app.ui.provider.jobs.ProviderJob
import com.quickify.app.ui.provider.jobs.ProviderJobsUiState
import com.quickify.app.ui.provider.jobs.ProviderJobsViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProviderJobsViewModelTest {

    private val confirmed = ProviderJob("job-1", "Plumbing", "Sandton", RequestStatus.CONFIRMED, null)
    private val enRoute = ProviderJob("job-2", "Electrical", "Rosebank", RequestStatus.EN_ROUTE, null)

    private lateinit var jobs: ProviderJobRepository
    private lateinit var lifecycle: LifecycleRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        jobs = mockk()
        lifecycle = mockk()
        coEvery { jobs.getProviderJobs() } returns Result.success(listOf(confirmed, enRoute))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun loaded(viewModel: ProviderJobsViewModel) = viewModel.state.value as ProviderJobsUiState.Loaded

    @Test
    fun loadsTheJobs() {
        val viewModel = ProviderJobsViewModel(jobs, lifecycle)
        assertEquals(listOf(confirmed, enRoute), loaded(viewModel).jobs)
    }

    @Test
    fun aFailedLoadIsReportedSoTheScreenCanRetry() {
        coEvery { jobs.getProviderJobs() } returns Result.failure(java.net.UnknownHostException())
        val viewModel = ProviderJobsViewModel(jobs, lifecycle)
        assertEquals(ProviderJobsUiState.Failed(LoadError.NO_INTERNET), viewModel.state.value)
    }

    @Test
    fun aConfirmedJobIsMarkedEnRouteAndStaysInTheList() {
        coEvery { lifecycle.markEnRoute("job-1") } returns LifecycleOutcome.Done(Unit)
        val viewModel = ProviderJobsViewModel(jobs, lifecycle)

        viewModel.advance(confirmed)

        coVerify(exactly = 1) { lifecycle.markEnRoute("job-1") }
        val state = loaded(viewModel)
        assertEquals(RequestStatus.EN_ROUTE, state.jobs.first { it.id == "job-1" }.status)
        assertTrue(state.actions.isEmpty())
    }

    @Test
    fun anEnRouteJobIsMarkedCompleteAndLeavesTheList() {
        coEvery { lifecycle.markComplete("job-2") } returns LifecycleOutcome.Done(Unit)
        val viewModel = ProviderJobsViewModel(jobs, lifecycle)

        viewModel.advance(enRoute)

        coVerify(exactly = 1) { lifecycle.markComplete("job-2") }
        assertEquals(listOf("job-1"), loaded(viewModel).jobs.map { it.id })
    }

    @Test
    fun aRejectedActionLeavesTheJobUnchangedAndShowsTheServerMessage() {
        coEvery { lifecycle.markEnRoute("job-1") } returns LifecycleOutcome.Rejected("Not found")
        val viewModel = ProviderJobsViewModel(jobs, lifecycle)

        viewModel.advance(confirmed)

        val state = loaded(viewModel)
        assertEquals(RequestStatus.CONFIRMED, state.jobs.first { it.id == "job-1" }.status)
        assertEquals(JobActionState.Rejected("Not found"), state.actions["job-1"])
    }

    @Test
    fun refreshPicksUpStatusChangesFromTheServer() {
        val accepted = confirmed.copy(status = RequestStatus.ACCEPTED)
        coEvery { jobs.getProviderJobs() } returns Result.success(listOf(accepted))
        val viewModel = ProviderJobsViewModel(jobs, lifecycle)
        assertEquals(RequestStatus.ACCEPTED, loaded(viewModel).jobs.single().status)

        coEvery { jobs.getProviderJobs() } returns Result.success(listOf(confirmed))
        viewModel.refresh()

        assertEquals(RequestStatus.CONFIRMED, loaded(viewModel).jobs.single().status)
    }

    @Test
    fun aFailedRefreshKeepsWhatIsAlreadyOnScreen() {
        val viewModel = ProviderJobsViewModel(jobs, lifecycle)
        coEvery { jobs.getProviderJobs() } returns Result.failure(java.io.IOException())

        viewModel.refresh()

        assertEquals(listOf(confirmed, enRoute), loaded(viewModel).jobs)
    }

    @Test
    fun aFailedActionCanBeRetried() {
        coEvery { lifecycle.markEnRoute("job-1") } returns LifecycleOutcome.Failed(LoadError.SERVER)
        val viewModel = ProviderJobsViewModel(jobs, lifecycle)

        viewModel.advance(confirmed)
        assertEquals(JobActionState.Failed(LoadError.SERVER), loaded(viewModel).actions["job-1"])

        coEvery { lifecycle.markEnRoute("job-1") } returns LifecycleOutcome.Done(Unit)
        viewModel.advance(confirmed)

        assertEquals(RequestStatus.EN_ROUTE, loaded(viewModel).jobs.first { it.id == "job-1" }.status)
    }
}
