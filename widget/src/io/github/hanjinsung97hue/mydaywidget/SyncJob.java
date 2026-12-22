package io.github.hanjinsung97hue.mydaywidget;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** 인터넷이 될 때 30분마다, 그리고 본앱에서 일정을 바꿨을 때 바로 새로 받아와요 */
public final class SyncJob extends JobService {
    private static final int ID = 1, NOW = 2;

    static void schedule(Context c) {
        JobScheduler s = c.getSystemService(JobScheduler.class);
        if (s.getPendingJob(ID) != null) return;
        s.schedule(new JobInfo.Builder(ID, new ComponentName(c, SyncJob.class))
            .setPeriodic(30 * 60 * 1000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
    }

    /** 본앱에서 방금 바꾼 내용을 위젯에 바로 보여줘요 */
    static void now(Context c) {
        if (!new Store(c).linked()) return;
        JobInfo.Builder b = new JobInfo.Builder(NOW, new ComponentName(c, SyncJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY);
        if (android.os.Build.VERSION.SDK_INT >= 31) b.setExpedited(true);
        c.getSystemService(JobScheduler.class).schedule(b.build());
    }

    static void cancel(Context c) { c.getSystemService(JobScheduler.class).cancel(ID); }

    @Override public boolean onStartJob(final JobParameters p) {
        new Thread() { @Override public void run() {
            if (p.getJobId() == NOW) {
                // 웹앱이 저장을 마칠 시간을 주고, 인터넷이 느려 늦게 저장된 경우를 위해 한 번 더 받아와요
                android.os.SystemClock.sleep(1500);
                Api.sync(SyncJob.this); Widget.drawAll(SyncJob.this, null);
                android.os.SystemClock.sleep(6000);
            }
            Api.sync(SyncJob.this); Updater.check(SyncJob.this, false); Widget.drawAll(SyncJob.this, null);
            jobFinished(p, false);
        } }.start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return false; }
}
