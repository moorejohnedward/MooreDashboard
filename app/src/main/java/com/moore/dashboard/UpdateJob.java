package com.moore.dashboard;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.os.Build;

/** Runs the updates: every 15 minutes (the shortest Android allows), and at once after a tap. */
public class UpdateJob extends JobService {
    static final int PERIODIC = 1, NORMAL = 2, ALL = 3, SPEED = 4;

    static void keepRunning(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        for (JobInfo j : js.getAllPendingJobs()) if (j.getId() == PERIODIC) return;
        js.schedule(new JobInfo.Builder(PERIODIC, new ComponentName(c, UpdateJob.class)).setPeriodic(15 * 60000L).setPersisted(true).build());
    }

    static void now(Context c, int kind) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        ComponentName me = new ComponentName(c, UpdateJob.class);
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                JobInfo.Builder b = new JobInfo.Builder(kind, me);
                JobInfo.Builder.class.getMethod("setExpedited", boolean.class).invoke(b, true);
                if (js.schedule(b.build()) == JobScheduler.RESULT_SUCCESS) return;
            } catch (Exception | LinkageError e) {
                // as an ordinary job then
            }
        }
        js.schedule(new JobInfo.Builder(kind, me).setMinimumLatency(0).setOverrideDeadline(0).build());
    }

    @Override
    public boolean onStartJob(final JobParameters p) {
        new Thread("update") {
            @Override
            public void run() {
                try {
                    if (p.getJobId() == SPEED) Updater.speed(UpdateJob.this);
                    else Updater.run(UpdateJob.this, p.getJobId() == ALL);
                } finally {
                    jobFinished(p, false);
                }
            }
        }.start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters p) {
        return false;
    }
}
