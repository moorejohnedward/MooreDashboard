package com.moore.dashboard;

import android.content.Context;
import android.health.connect.AggregateRecordsRequest;
import android.health.connect.AggregateRecordsResponse;
import android.health.connect.HealthConnectException;
import android.health.connect.HealthConnectManager;
import android.health.connect.ReadRecordsRequestUsingFilters;
import android.health.connect.ReadRecordsResponse;
import android.health.connect.TimeInstantRangeFilter;
import android.health.connect.datatypes.HeartRateRecord;
import android.health.connect.datatypes.StepsRecord;
import android.os.Build;
import android.os.OutcomeReceiver;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import org.json.JSONException;
import org.json.JSONObject;

/** Steps and heart rate out of Health Connect, where Samsung Health puts what the watch has measured. Android 14 and later. */
final class Health {
    private Health() {}

    static final String STEPS = "android.permission.health.READ_STEPS", HEART = "android.permission.health.READ_HEART_RATE", BACKGROUND = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND";

    /** Waits up to 8 s. What could not be read keeps its last value. */
    static JSONObject read(Context c, JSONObject old, long now) throws JSONException {
        JSONObject h = old == null ? new JSONObject() : new JSONObject(old.toString());
        h.remove("note");
        if (Build.VERSION.SDK_INT < 34) return h.put("note", "NEEDS ANDROID 14");
        boolean steps = Phone.has(c, STEPS), heart = Phone.has(c, HEART);
        if (!steps && !heart) return new JSONObject().put("note", "SET UP IN APP");
        h.put("note", "NO DATA YET");
        try {
            Reader.read(c, h, now, steps, heart);
        } catch (Exception | LinkageError e) {
            h.put("note", "CAN'T READ");
        }
        return h;
    }

    /** Apart, so that phones without these classes never load it. */
    private static final class Reader {
        static void read(Context c, final JSONObject h, final long now, boolean steps, boolean heart) throws Exception {
            HealthConnectManager m = (HealthConnectManager) c.getSystemService(HealthConnectManager.class);
            if (m == null) throw new IllegalStateException();
            final CountDownLatch wait = new CountDownLatch((steps ? 1 : 0) + (heart ? 1 : 0));
            Executor direct = new Executor() {
                @Override
                public void execute(Runnable r) {
                    r.run();
                }
            };
            final long[] count = {-1}, bpm = {-1, 0};
            Instant end = Instant.ofEpochMilli(now);
            if (steps) {
                TimeInstantRangeFilter day = new TimeInstantRangeFilter.Builder().setStartTime(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()).setEndTime(end).build();
                m.aggregate(new AggregateRecordsRequest.Builder<Long>(day).addAggregationType(StepsRecord.STEPS_COUNT_TOTAL).build(), direct, new OutcomeReceiver<AggregateRecordsResponse<Long>, HealthConnectException>() {
                    @Override
                    public void onResult(AggregateRecordsResponse<Long> r) {
                        Long n = r.get(StepsRecord.STEPS_COUNT_TOTAL);
                        count[0] = n == null ? -1 : n;
                        wait.countDown();
                    }

                    @Override
                    public void onError(HealthConnectException e) {
                        wait.countDown();
                    }
                });
            }
            if (heart) {
                TimeInstantRangeFilter recent = new TimeInstantRangeFilter.Builder().setStartTime(end.minusSeconds(86400)).setEndTime(end).build();
                m.readRecords(new ReadRecordsRequestUsingFilters.Builder<HeartRateRecord>(HeartRateRecord.class).setTimeRangeFilter(recent).setAscending(false).setPageSize(20).build(), direct, new OutcomeReceiver<ReadRecordsResponse<HeartRateRecord>, HealthConnectException>() {
                    @Override
                    public void onResult(ReadRecordsResponse<HeartRateRecord> r) {
                        List<HeartRateRecord> list = r.getRecords();
                        for (HeartRateRecord record : list) {
                            for (HeartRateRecord.HeartRateSample s : record.getSamples()) {
                                long at = s.getTime().toEpochMilli();
                                if (at <= bpm[1]) continue;
                                bpm[0] = s.getBeatsPerMinute();
                                bpm[1] = at;
                            }
                        }
                        wait.countDown();
                    }

                    @Override
                    public void onError(HealthConnectException e) {
                        wait.countDown();
                    }
                });
            }
            wait.await(8, TimeUnit.SECONDS);
            if (count[0] >= 0) h.put("steps", count[0]).put("at", now);
            if (bpm[0] > 0) h.put("bpm", bpm[0]).put("bpmAt", bpm[1]);
        }
    }
}
