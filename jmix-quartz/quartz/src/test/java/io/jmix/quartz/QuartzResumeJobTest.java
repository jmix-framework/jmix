/*
 * Copyright 2026 Haulmont.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.jmix.quartz;

import io.jmix.core.CoreConfiguration;
import io.jmix.data.DataConfiguration;
import io.jmix.eclipselink.EclipselinkConfiguration;
import io.jmix.quartz.model.JobModel;
import io.jmix.quartz.model.JobState;
import io.jmix.quartz.service.QuartzService;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.AdditionalAnswers;
import org.mockito.Mockito;
import org.quartz.CronScheduleBuilder;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.ScheduleBuilder;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.SimpleScheduleBuilder;
import org.quartz.Trigger;
import org.quartz.Trigger.TriggerState;
import org.quartz.TriggerBuilder;
import org.quartz.TriggerKey;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import test_support.TestFailingJob;
import test_support.TestNonConcurrentJob;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(
        classes = {
                CoreConfiguration.class,
                DataConfiguration.class,
                EclipselinkConfiguration.class,
                QuartTestApplication.class
        }
)
//The job store is configured as in applications, see the comment in QuartzJobStoreLockingTest.
@TestPropertySource(properties = {
        "spring.quartz.properties.org.quartz.jobStore.class=io.jmix.quartz.impl.JmixLocalDataSourceJobStore",
        "spring.quartz.properties.org.quartz.jobStore.useDBLocks=true",
        "spring.quartz.scheduler-name=quartzResumeJobTestScheduler",
        "spring.jmx.enabled=false"})
public class QuartzResumeJobTest {

    static final String TRIGGER_GROUP = "resumeJobTriggerGroup";
    static final JobKey JOB_KEY = JobKey.jobKey("resumeFailedJob", "resumeJobGroup");
    static final TriggerKey CRON_TRIGGER_KEY = TriggerKey.triggerKey("resumeCronTrigger", TRIGGER_GROUP);
    static final TriggerKey SIMPLE_TRIGGER_KEY = TriggerKey.triggerKey("resumeSimpleTrigger", TRIGGER_GROUP);
    static final TriggerKey FINITE_TRIGGER_KEY = TriggerKey.triggerKey("resumeFiniteTrigger", TRIGGER_GROUP);
    static final TriggerKey ONE_TIME_TRIGGER_KEY = TriggerKey.triggerKey("resumeOneTimeTrigger", TRIGGER_GROUP);
    static final JobKey NON_CONCURRENT_JOB_KEY = JobKey.jobKey("resumeNonConcurrentJob", "resumeJobGroup");

    @Autowired
    private Scheduler scheduler;

    @Autowired
    private QuartzService quartzService;

    @Autowired
    private AutowireCapableBeanFactory beanFactory;

    /**
     * Creates a job with two triggers that are far from their next fire time and lets its one-time trigger fail,
     * which puts all the triggers into the error state.
     */
    @BeforeEach
    void createFailedJob() throws SchedulerException {
        JobDetail jobDetail = JobBuilder.newJob(TestFailingJob.class)
                .withIdentity(JOB_KEY)
                .storeDurably()
                .build();
        scheduler.addJob(jobDetail, false);

        Date futureDate = Date.from(Instant.now().plus(1, ChronoUnit.HOURS));
        scheduleTrigger(CRON_TRIGGER_KEY, futureDate, CronScheduleBuilder.cronSchedule("0 0 0 * * ?"));
        scheduleTrigger(SIMPLE_TRIGGER_KEY, futureDate, SimpleScheduleBuilder.repeatMinutelyForever());
        scheduleTrigger(ONE_TIME_TRIGGER_KEY, new Date(), SimpleScheduleBuilder.simpleSchedule());

        Awaitility.await()
                .atMost(Duration.ofSeconds(30))
                .until(() -> scheduler.getTriggerState(ONE_TIME_TRIGGER_KEY) == TriggerState.ERROR);
        assertTriggerState(TriggerState.ERROR, CRON_TRIGGER_KEY);
        assertTriggerState(TriggerState.ERROR, SIMPLE_TRIGGER_KEY);
    }

    @AfterEach
    void tearDown() throws SchedulerException {
        TestNonConcurrentJob.released.countDown();
        scheduler.deleteJob(JOB_KEY);
        scheduler.deleteJob(NON_CONCURRENT_JOB_KEY);
    }

    @Test
    void testResumeReactivatesTriggersInErrorState() throws SchedulerException {
        Date nextFireTime = scheduler.getTrigger(CRON_TRIGGER_KEY).getNextFireTime();

        quartzService.resumeJob(JOB_KEY.getName(), JOB_KEY.getGroup());

        assertTriggerState(TriggerState.NORMAL, CRON_TRIGGER_KEY);
        assertTriggerState(TriggerState.NORMAL, SIMPLE_TRIGGER_KEY);
        Assertions.assertEquals(nextFireTime, scheduler.getTrigger(CRON_TRIGGER_KEY).getNextFireTime());
        Assertions.assertEquals(JobState.NORMAL, getJobState());
    }

    @Test
    void testResumeReactivatesBothPausedTriggersAndTriggersInErrorState() throws SchedulerException {
        scheduler.resetTriggerFromErrorState(CRON_TRIGGER_KEY);
        assertTriggerState(TriggerState.NORMAL, CRON_TRIGGER_KEY);
        quartzService.pauseJob(JOB_KEY.getName(), JOB_KEY.getGroup());
        assertTriggerState(TriggerState.PAUSED, CRON_TRIGGER_KEY);
        assertTriggerState(TriggerState.ERROR, SIMPLE_TRIGGER_KEY);

        quartzService.resumeJob(JOB_KEY.getName(), JOB_KEY.getGroup());

        assertTriggerState(TriggerState.NORMAL, CRON_TRIGGER_KEY);
        assertTriggerState(TriggerState.NORMAL, SIMPLE_TRIGGER_KEY);
    }

    @Test
    void testResumeKeepsErrorStateOfTriggerOfFailedImmediateExecution() throws SchedulerException {
        quartzService.executeNow(JOB_KEY.getName(), JOB_KEY.getGroup());
        awaitErrorTriggers(JOB_KEY, 4);
        Set<TriggerKey> immediateTriggerKeys = getTriggerKeys(JOB_KEY);
        immediateTriggerKeys.removeAll(Set.of(CRON_TRIGGER_KEY, SIMPLE_TRIGGER_KEY, ONE_TIME_TRIGGER_KEY));
        TriggerKey immediateTriggerKey = immediateTriggerKeys.iterator().next();

        quartzService.resumeJob(JOB_KEY.getName(), JOB_KEY.getGroup());

        assertTriggerState(TriggerState.ERROR, immediateTriggerKey);
        assertTriggerState(TriggerState.NORMAL, CRON_TRIGGER_KEY);
        assertTriggerState(TriggerState.NORMAL, SIMPLE_TRIGGER_KEY);
    }

    @Test
    void testResumeKeepsErrorStateOfTriggerWithoutNextFireTime() throws SchedulerException {
        //The only run of the trigger has failed, so there is nothing to resume.
        Assertions.assertNull(scheduler.getTrigger(ONE_TIME_TRIGGER_KEY).getNextFireTime());

        quartzService.resumeJob(JOB_KEY.getName(), JOB_KEY.getGroup());

        assertTriggerState(TriggerState.ERROR, ONE_TIME_TRIGGER_KEY);
    }

    @Test
    void testResumeKeepsErrorStateOfFiniteTriggerAfterFailedLastRun() throws SchedulerException {
        scheduleTrigger(FINITE_TRIGGER_KEY, new Date(), SimpleScheduleBuilder.simpleSchedule()
                .withIntervalInMilliseconds(1)
                .withRepeatCount(1));
        awaitErrorTriggers(JOB_KEY, 4);
        //The first run has failed. The trigger still has the second one, so it is resumed and fails again.
        quartzService.resumeJob(JOB_KEY.getName(), JOB_KEY.getGroup());
        Awaitility.await()
                .atMost(Duration.ofSeconds(30))
                .until(() -> !scheduler.getTrigger(FINITE_TRIGGER_KEY).mayFireAgain()
                        && scheduler.getTriggerState(FINITE_TRIGGER_KEY) == TriggerState.ERROR);

        quartzService.resumeJob(JOB_KEY.getName(), JOB_KEY.getGroup());

        assertTriggerState(TriggerState.ERROR, FINITE_TRIGGER_KEY);
        assertTriggerState(TriggerState.NORMAL, CRON_TRIGGER_KEY);
    }

    @Test
    void testResumedTriggerWaitsForRunningNonConcurrentJob() throws Exception {
        TestNonConcurrentJob.reset();
        TriggerKey triggerKey = TriggerKey.triggerKey("resumeNonConcurrentTrigger", TRIGGER_GROUP);
        scheduler.addJob(JobBuilder.newJob(TestNonConcurrentJob.class)
                .withIdentity(NON_CONCURRENT_JOB_KEY)
                .storeDurably()
                .build(), false);
        scheduleTrigger(NON_CONCURRENT_JOB_KEY, triggerKey, Date.from(Instant.now().plus(1, ChronoUnit.HOURS)),
                SimpleScheduleBuilder.repeatMinutelyForever());
        TestNonConcurrentJob.failing = true;
        quartzService.executeNow(NON_CONCURRENT_JOB_KEY.getName(), NON_CONCURRENT_JOB_KEY.getGroup());
        awaitErrorTriggers(NON_CONCURRENT_JOB_KEY, 2);
        TestNonConcurrentJob.failing = false;
        quartzService.executeNow(NON_CONCURRENT_JOB_KEY.getName(), NON_CONCURRENT_JOB_KEY.getGroup());
        Assertions.assertTrue(TestNonConcurrentJob.started.await(30, TimeUnit.SECONDS));

        quartzService.resumeJob(NON_CONCURRENT_JOB_KEY.getName(), NON_CONCURRENT_JOB_KEY.getGroup());

        assertTriggerState(TriggerState.BLOCKED, triggerKey);
        TestNonConcurrentJob.released.countDown();
        Awaitility.await()
                .atMost(Duration.ofSeconds(30))
                .until(() -> scheduler.getTriggerState(triggerKey) == TriggerState.NORMAL);
    }

    @Test
    void testFailedResumeKeepsErrorStateOfAllTriggers() throws SchedulerException {
        QuartzService failingQuartzService =
                createQuartzServiceFailingOnSecondPause(new SchedulerException("Simulated job store failure"));

        failingQuartzService.resumeJob(JOB_KEY.getName(), JOB_KEY.getGroup());

        assertTriggerState(TriggerState.ERROR, CRON_TRIGGER_KEY);
        assertTriggerState(TriggerState.ERROR, SIMPLE_TRIGGER_KEY);
    }

    @Test
    void testErrorDuringResumeRollsBackTransaction() throws SchedulerException {
        QuartzService failingQuartzService =
                createQuartzServiceFailingOnSecondPause(new NoClassDefFoundError("Simulated missing class"));

        Assertions.assertThrows(NoClassDefFoundError.class,
                () -> failingQuartzService.resumeJob(JOB_KEY.getName(), JOB_KEY.getGroup()));

        Assertions.assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        assertTriggerState(TriggerState.ERROR, CRON_TRIGGER_KEY);
        assertTriggerState(TriggerState.ERROR, SIMPLE_TRIGGER_KEY);
    }

    /**
     * Creates a service whose scheduler pauses the first trigger and throws the given failure on the second one.
     */
    private QuartzService createQuartzServiceFailingOnSecondPause(Throwable failure) throws SchedulerException {
        Scheduler failingScheduler = Mockito.mock(Scheduler.class, AdditionalAnswers.delegatesTo(scheduler));
        Mockito.doAnswer(AdditionalAnswers.<TriggerKey>answerVoid(scheduler::pauseTrigger))
                .doThrow(failure)
                .when(failingScheduler).pauseTrigger(Mockito.any());
        QuartzService failingQuartzService = new QuartzService();
        beanFactory.autowireBean(failingQuartzService);
        ReflectionTestUtils.setField(failingQuartzService, "scheduler", failingScheduler);
        return failingQuartzService;
    }

    private void scheduleTrigger(TriggerKey triggerKey, Date startDate, ScheduleBuilder<?> scheduleBuilder)
            throws SchedulerException {
        scheduleTrigger(JOB_KEY, triggerKey, startDate, scheduleBuilder);
    }

    private void scheduleTrigger(JobKey jobKey, TriggerKey triggerKey, Date startDate,
                                 ScheduleBuilder<?> scheduleBuilder) throws SchedulerException {
        Trigger trigger = TriggerBuilder.newTrigger()
                .withIdentity(triggerKey)
                .forJob(jobKey)
                .startAt(startDate)
                .withSchedule(scheduleBuilder)
                .build();
        scheduler.scheduleJob(trigger);
    }

    private Set<TriggerKey> getTriggerKeys(JobKey jobKey) throws SchedulerException {
        Set<TriggerKey> triggerKeys = new HashSet<>();
        for (Trigger trigger : scheduler.getTriggersOfJob(jobKey)) {
            triggerKeys.add(trigger.getKey());
        }
        return triggerKeys;
    }

    private void awaitErrorTriggers(JobKey jobKey, int expectedCount) {
        Awaitility.await()
                .atMost(Duration.ofSeconds(30))
                .until(() -> getTriggerStates(jobKey).equals(Collections.nCopies(expectedCount, TriggerState.ERROR)));
    }

    private List<TriggerState> getTriggerStates(JobKey jobKey) throws SchedulerException {
        List<TriggerState> triggerStates = new ArrayList<>();
        for (TriggerKey triggerKey : getTriggerKeys(jobKey)) {
            triggerStates.add(scheduler.getTriggerState(triggerKey));
        }
        return triggerStates;
    }

    private void assertTriggerState(TriggerState expectedState, TriggerKey triggerKey) throws SchedulerException {
        Assertions.assertEquals(expectedState, scheduler.getTriggerState(triggerKey), triggerKey.toString());
    }

    private JobState getJobState() {
        return quartzService.getAllJobs().stream()
                .filter(jobModel -> JOB_KEY.getName().equals(jobModel.getJobName()))
                .findFirst()
                .map(JobModel::getJobState)
                .orElseThrow();
    }
}
