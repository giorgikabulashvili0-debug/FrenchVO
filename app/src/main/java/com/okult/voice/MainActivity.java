package com.okult.voice;

import android.app.Activity;
import android.content.*;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.speech.tts.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private TextToSpeech tts;
    private RyanEngine john;
    private EditText input;
    private Spinner voices;
    private TextView status, speedLabel;
    private Button preview, save;
    private float rate=.94f;
    private Spinner styles;
    private static final int[] SIDS={17,16,14,12,13,11,3,7};
    private boolean androidReady=false, destroyed=false;
    private final List<Voice> systemVoices=new ArrayList<>();
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private volatile int generation=0;
    private MediaPlayer player;
    private File systemFile;
    private String systemId;
    private boolean systemSave;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b); setContentView(R.layout.activity_main);
        input=findViewById(R.id.textInput); voices=findViewById(R.id.voiceSpinner);
        status=findViewById(R.id.statusText); speedLabel=findViewById(R.id.speedLabel);
        preview=findViewById(R.id.previewButton); save=findViewById(R.id.saveButton);
        john=new RyanEngine(getApplicationContext());
        input.setText(getSharedPreferences("voice",0).getString("script",""));
        setVoices(); styles=findViewById(R.id.styleSpinner);
        styles.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Mystery documentary","Natural narration"}));
        status.setText("Kokoro — offline neural voices. Preview first, then export up to 30,000 characters.");
        String previousPhase=getSharedPreferences("voice",0).getString("phase","");
        if(!previousPhase.isEmpty())status.setText("Previous generation stopped at: "+previousPhase+". Try again or try a short preview.");
        ((SeekBar)findViewById(R.id.speedSeek)).setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean u){rate=.7f+p/100f;speedLabel.setText(String.format(Locale.US,"Speed: %.2f×",rate));}
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
        });
        preview.setOnClickListener(v->start(false)); save.setOnClickListener(v->start(true));
        findViewById(R.id.stopButton).setOnClickListener(v->{cancel();getSharedPreferences("voice",0).edit().remove("phase").apply();busy(false);status.setText("Stopped.");});
    }
    private void setVoices(){
        String[] names={"Onyx — US male","Michael — US male","Fenrir — US male","Echo — US male","Eric — US male","Adam — US male","Heart — US female","Nova — US female"};
        voices.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names));
    }
    private void busy(boolean value){preview.setEnabled(!value);save.setEnabled(!value);voices.setEnabled(!value);styles.setEnabled(!value);input.setEnabled(!value);getWindow().getDecorView().setKeepScreenOn(value);}
    private void cancel(){generation++; systemId=null;if(tts!=null)tts.stop();if(player!=null){player.release();player=null;}}
    private void start(boolean exporting){
        String text=input.getText().toString().trim();
        if(text.isEmpty()){status.setText("Paste your English script.");return;}
        int selected=voices.getSelectedItemPosition();int limit=30000;
        if(text.length()>limit){status.setText("Maximum for this voice: "+limit+" characters (including spaces).");return;}
        cancel();final int job=generation;final float speed=rate;
        getSharedPreferences("voice",0).edit().putString("script",text).putString("phase","Starting generation").commit();
        busy(true);status.setText("Generating…");
        final int sid=SIDS[Math.max(0,selected)]; final boolean cinematic=styles.getSelectedItemPosition()==0;
        final String renderText=exporting?text:text.substring(0,Math.min(text.length(),350));
        {
            worker.execute(()->{
                File file=new File(getCacheDir(),"Kokoro_"+job+".wav");
                try{
                    john.generate(renderText,speed,sid,cinematic,file,new RyanEngine.Listener(){
                        public boolean cancelled(){return job!=generation;}
                        public void progress(String message){runOnUiThread(()->{if(job==generation)status.setText(message);});}
                    });
                    if(job!=generation)return;
                    getSharedPreferences("voice",0).edit().remove("phase").apply();
                    if(exporting)export(file,job);
                    else runOnUiThread(()->play(file,job));
                }catch(CancellationException ignored){}catch(Throwable e){fail(e,job);}
                finally{if(exporting||job!=generation)file.delete();}
            });
        }
    }
    private void play(File file,int job){
        if(job!=generation){file.delete();return;}
        try{
            player=new MediaPlayer();player.setDataSource(file.getPath());player.prepare();
            player.setOnCompletionListener(p->{p.release();player=null;file.delete();busy(false);status.setText("Done.");});
            player.start();status.setText("Playing narration…");
        }catch(Exception e){file.delete();fail(e,job);}
    }
    private void export(File file,int job)throws Exception{
        if(job!=generation)return;
        String name="OKULTVoice_"+System.currentTimeMillis()+".wav";
        ContentValues values=new ContentValues();values.put(MediaStore.Downloads.DISPLAY_NAME,name);
        values.put(MediaStore.Downloads.MIME_TYPE,"audio/wav");values.put(MediaStore.Downloads.RELATIVE_PATH,"Download/OKULTVoice");values.put(MediaStore.Downloads.IS_PENDING,1);
        ContentResolver resolver=getContentResolver();Uri uri=resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
        if(uri==null)throw new IOException("Could not create file");
        try{
            try(InputStream in=new FileInputStream(file);OutputStream out=resolver.openOutputStream(uri)){
                if(out==null)throw new IOException("Storage unavailable");byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))!=-1){if(job!=generation)throw new CancellationException();out.write(buf,0,n);}
            }
            values.clear();values.put(MediaStore.Downloads.IS_PENDING,0);resolver.update(uri,values,null,null);
            runOnUiThread(()->{if(job==generation&&!destroyed){busy(false);status.setText("Saved: Downloads/OKULTVoice/"+name);}});
        }catch(Exception e){resolver.delete(uri,null,null);throw e;}
    }
    private void fail(Throwable e,int job){runOnUiThread(()->{if(job==generation&&!destroyed){busy(false);status.setText("Error: "+e.getClass().getSimpleName()+" — "+e.getMessage());}});}
    @Override protected void onPause(){getSharedPreferences("voice",0).edit().putString("script",input.getText().toString()).apply();super.onPause();}
    @Override protected void onDestroy(){destroyed=true;cancel();if(tts!=null)tts.shutdown();worker.execute(()->john.release());worker.shutdown();super.onDestroy();}
}
