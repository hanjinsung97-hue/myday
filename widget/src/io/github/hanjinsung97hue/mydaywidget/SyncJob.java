package io.github.hanjinsung97hue.mydaywidget;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** 인터넷이 될 때 30분마다 새로 받아와요 */
public final class SyncJob extends JobService {
    private static final int ID = 1;

    static void schedule(Context c) {
        JobScheduler s = c.getSystemService(JobScheduler.class);
        if (s.getPendingJob(ID) != null) return;
        s.schedule(new JobInfo.Builder(ID, new ComponentName(c, SyncJob.class))
            .setPeriodic(30 * 60 * 1000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
    }

    static void cancel(Context c) { c.getSystemService(JobScheduler.class).cancel(ID); }

    @Override public boolean onStartJob(final JobParameters p) {
        new Thread() { @Override public void run() {
            Api.sync(SyncJob.this); Updater.check(SyncJob.this, false); Widget.drawAll(SyncJob.this, null);
            jobFinished(p, false);
        } }.start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return false; }
}
