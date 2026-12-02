package dk.quietsnap;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;
public class AlarmReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context context,Intent intent){
  int id=intent==null?1:intent.getIntExtra("alarm_id",1);
  Log.i("QuietSnapAlarm","Received scheduled capture alarm "+id);
  Intent service=new Intent(context,CaptureService.class).putExtra("alarm_id",id);
  if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O) context.startForegroundService(service); else context.startService(service);
  AlarmScheduler.schedule(context);
 }
}
