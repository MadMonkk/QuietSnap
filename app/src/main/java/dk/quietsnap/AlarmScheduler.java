package dk.quietsnap;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;
import java.util.Calendar;
final class AlarmScheduler {
    private static final String TAG = "QuietSnapAlarm";
    static void schedule(Context c) {
        SharedPreferences p=c.getSharedPreferences("settings",Context.MODE_PRIVATE);
        AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(am==null){Log.e(TAG,"AlarmManager unavailable");return;}
        set(c,am,1,p.getInt("t1",480));
        if(p.getBoolean("second",true)) set(c,am,2,p.getInt("t2",960)); else cancel(c,am,2);
    }
    private static void set(Context c,AlarmManager am,int id,int minute){
        Calendar cal=Calendar.getInstance(); cal.set(Calendar.HOUR_OF_DAY,minute/60); cal.set(Calendar.MINUTE,minute%60); cal.set(Calendar.SECOND,0); cal.set(Calendar.MILLISECOND,0);
        if(cal.getTimeInMillis()<=System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR,1);
        PendingIntent pi=pending(c,id); long when=cal.getTimeInMillis();
        Intent showIntent = new Intent(c, MainActivity.class);
        int showFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (android.os.Build.VERSION.SDK_INT >= 23) showFlags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent showPi = PendingIntent.getActivity(c, 100 + id, showIntent, showFlags);
        am.setAlarmClock(new AlarmManager.AlarmClockInfo(when,showPi),pi);
        Log.i(TAG,"Scheduled alarm "+id+" for "+cal.getTime());
    }
    private static PendingIntent pending(Context c,int id){
        Intent i=new Intent(c,AlarmReceiver.class).setAction("dk.quietsnap.ALARM_"+id).putExtra("alarm_id",id);
        int flags=PendingIntent.FLAG_UPDATE_CURRENT; if(android.os.Build.VERSION.SDK_INT>=23) flags|=PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c,id,i,flags);
    }
    private static void cancel(Context c,AlarmManager am,int id){am.cancel(pending(c,id));Log.i(TAG,"Cancelled alarm "+id);}
    private AlarmScheduler(){}
}
