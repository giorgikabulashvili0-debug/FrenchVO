package com.okult.voice;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.net.Uri;
import android.provider.MediaStore;
import android.text.InputType;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
public class MainActivity extends Activity {
 final ExecutorService worker=Executors.newSingleThreadExecutor();
 EditText script,key,server,token,voice;Spinner engine;SeekBar energy,emotion,pace;TextView status;Button preview,save,stop;CheckBox mastering;volatile boolean canceled;volatile HttpURLConnection connection;boolean busy;MediaPlayer player;
 final int ink=Color.rgb(85,83,79),red=Color.rgb(151,0,10),paper=Color.rgb(223,208,179);
 LinearLayout root;
 void label(String s){TextView v=new TextView(this);v.setText(s);v.setTextColor(ink);root.addView(v);}
 EditText field(String hint,String value,boolean secret){EditText e=new EditText(this);e.setHint(hint);e.setText(value);e.setSingleLine(true);if(secret)e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);root.addView(e);return e;}
 SeekBar slider(String name,int max,int value,int offset){TextView t=new TextView(this);t.setTextColor(ink);root.addView(t);SeekBar s=new SeekBar(this);s.setMax(max);s.setProgress(value-offset);t.setText(name+": "+value);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar a,int b,boolean c){t.setText(name+": "+(b+offset));}public void onStartTrackingTouch(SeekBar a){}public void onStopTrackingTouch(SeekBar a){}});root.addView(s);return s;}
 Button button(String text){Button b=new Button(this);b.setText(text);b.setTextColor(Color.WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(red));root.addView(b);return b;}
 @Override public void onCreate(Bundle b){super.onCreate(b);ScrollView sc=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(1);root.setPadding(24,30,24,30);root.setBackgroundColor(paper);sc.addView(root);setContentView(sc);
 label("OK.ULT | VOICE STUDIO 4.0 BETA");label("Select a synthesis engine");
 engine=new Spinner(this);engine.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Gemini 3.8 Flash TTS","Qwen3 1.7B CustomVoice","Qwen3 1.7B VoiceDesign (preview only)"}));root.addView(engine);
 key=field("Gemini API key (not saved)","",true);
 server=field("Qwen server URL, e.g. http://192.168.1.20:8765","",false);token=field("Qwen server token (not saved)","",true);
 voice=field("Voice name","Charon",false);
 engine.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> a,View v,int i,long id){voice.setText(i==0?"Charon":"Ryan");key.setVisibility(i==0?View.VISIBLE:View.GONE);server.setVisibility(i==0?View.GONE:View.VISIBLE);token.setVisibility(i==0?View.GONE:View.VISIBLE);voice.setVisibility(i==2?View.GONE:View.VISIBLE);}public void onNothingSelected(AdapterView<?> a){}});
 energy=slider("Energy",100,80,0);emotion=slider("Emotion",100,85,0);pace=slider("Target WPM",80,150,110);
 mastering=new CheckBox(this);mastering.setText("Speech gain / compression / peak protection");mastering.setChecked(true);root.addView(mastering);
 label("English narration (max 30,000 characters)");script=new EditText(this);script.setGravity(Gravity.TOP);script.setMinLines(7);script.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);script.setText(getPreferences(0).getString("draft",""));root.addView(script);
 preview=button("Preview");save=button("Generate & save WAV");stop=button("Cancel");stop.setEnabled(false);status=new TextView(this);status.setTextColor(ink);root.addView(status);
 status.setText("Gemini uses your API quota. Qwen requires a running local computer server. No automatic paid fallback.");
 preview.setOnClickListener(v->start(false));save.setOnClickListener(v->start(true));stop.setOnClickListener(v->{canceled=true;HttpURLConnection c=connection;if(c!=null)c.disconnect();status.setText("Cancelling…");});
 }
 void lock(boolean value){busy=value;for(View v:new View[]{preview,save,engine,key,server,token,voice,script,energy,emotion,pace,mastering})v.setEnabled(!value);stop.setEnabled(value);getWindow().getDecorView().setKeepScreenOn(value);}
 String style(int e,int m,int p){return "Engaging historical documentary delivery, clear projected speech, confident and articulate, natural rhythmic variation, purposeful stress on important words, curiosity and controlled suspense. No whispering or sleepy drawl. Energy "+e+"/100, emotional intensity "+m+"/100, aim for "+p+" words per minute. Avoid exaggerated horror acting.";}
 void start(boolean exporting){if(busy)return;final String text=script.getText().toString().trim();final int mode=engine.getSelectedItemPosition();final String api=key.getText().toString().trim(),url=server.getText().toString().trim(),secret=token.getText().toString().trim(),speaker=voice.getText().toString().trim();final String direction=style(energy.getProgress(),emotion.getProgress(),110+pace.getProgress());final boolean master=mastering.isChecked();
 if(text.isEmpty()||text.length()>30000){status.setText("Enter 1–30,000 characters.");return;}
 if(mode==0&&api.isEmpty()){status.setText("Enter your own Gemini API key.");return;}
 if(mode!=0&&(url.isEmpty()||secret.isEmpty())){status.setText("Enter local Qwen server URL and token.");return;}
 if(mode==2&&exporting){status.setText("VoiceDesign is a preview experiment; use CustomVoice for long-form export.");return;}
 if(mode==0&&speaker.isEmpty()){status.setText("Enter Gemini voice name or voice ID.");return;}
 if(mode==1&&!speaker.equalsIgnoreCase("Ryan")&&!speaker.equalsIgnoreCase("Aiden")){status.setText("Choose Ryan or Aiden.");return;}
 if(player!=null){player.release();player=null;}getPreferences(0).edit().putString("draft",text).apply();canceled=false;lock(true);
 worker.execute(()->{File out=null;boolean keep=false;try{
 List<String> chunks=StudioAudio.split(text,exporting?(mode==0?1800:750):350);if(!exporting)chunks=chunks.subList(0,1);
 out=File.createTempFile("okult-",".wav",getCacheDir());
 try(RandomAccessFile f=new RandomAccessFile(out,"rw")){f.write(new byte[44]);long previous=0;for(int i=0;i<chunks.size();i++){if(canceled)throw new IOException("Cancelled");final int n=i+1,total=chunks.size();runOnUiThread(()->status.setText("Generating "+n+" / "+total+"…"));
 if(mode==0&&i>0){while(SystemClock.elapsedRealtime()-previous<25000){if(canceled)throw new IOException("Cancelled");Thread.sleep(200);}}previous=SystemClock.elapsedRealtime();
 byte[] wav=mode==0?gemini(api,speaker,chunks.get(i),direction):qwen(url,secret,mode,speaker,chunks.get(i),direction);
 byte[] pcm=StudioAudio.pcm(wav);if(master)StudioAudio.master(pcm);if(canceled)throw new IOException("Cancelled");f.write(pcm);
 }StudioAudio.finish(f);}
 if(canceled)throw new IOException("Cancelled");if(exporting){String name=export(out);runOnUiThread(()->status.setText("Saved: Downloads/OKULTVoice/"+name));}else{final File p=out;keep=true;runOnUiThread(()->{try{player=new MediaPlayer();player.setDataSource(p.getPath());player.prepare();player.setOnCompletionListener(x->{x.release();player=null;p.delete();});player.start();status.setText("Playing preview");}catch(Exception x){p.delete();status.setText("Preview failed");}});}
 }catch(Exception x){final String message=canceled?"Cancelled":x.getMessage();runOnUiThread(()->status.setText("Stopped: "+message));}finally{if(out!=null&&!keep)out.delete();runOnUiThread(()->lock(false));}});
 }
 byte[] post(URL url,String header,String secret,JSONObject body)throws Exception{HttpURLConnection c=(HttpURLConnection)url.openConnection();connection=c;try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(20000);c.setReadTimeout(600000);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty(header,secret);try(OutputStream o=c.getOutputStream()){o.write(body.toString().getBytes("UTF-8"));}int code=c.getResponseCode();if(code!=200){throw new IOException(code==429?"Quota/rate limit reached. No automatic retry.":"HTTP "+code+" — check credentials and server logs.");}try(InputStream in=c.getInputStream();ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(canceled)throw new IOException("Cancelled");if(o.size()+n>40000000)throw new IOException("Response too large");o.write(buf,0,n);}return o.toByteArray();}}finally{connection=null;c.disconnect();}}
 byte[] gemini(String api,String voice,String text,String style)throws Exception{
 JSONObject metadata=new JSONObject().put("type","speech_metadata").put("style",style);
 JSONObject content=new JSONObject().put("type","text").put("text",text).put("annotations",new JSONArray().put(metadata));
 JSONObject request=new JSONObject().put("model","gemini-3.8-flash-tts").put("input",new JSONArray().put(new JSONObject().put("type","user_input").put("content",new JSONArray().put(content)))).put("response_format",new JSONObject().put("type","audio")).put("generation_config",new JSONObject().put("speech_config",new JSONArray().put(new JSONObject().put("voice",voice))));
 JSONObject result=new JSONObject(new String(post(new URL("https://generativelanguage.googleapis.com/v1beta/interactions"),"x-goog-api-key",api,request),"UTF-8"));
 JSONArray steps=result.optJSONArray("steps");String audio=null;if(steps!=null)for(int i=0;i<steps.length();i++){JSONObject step=steps.getJSONObject(i);if(!"model_output".equals(step.optString("type")))continue;JSONArray parts=step.optJSONArray("content");if(parts!=null)for(int j=0;j<parts.length();j++){JSONObject part=parts.getJSONObject(j);if("audio".equals(part.optString("type")))audio=part.optString("data");}}
 if(audio==null||audio.isEmpty())throw new IOException("No audio returned by Gemini");return Base64.decode(audio,Base64.DEFAULT);
 }
 byte[] qwen(String endpoint,String secret,int mode,String speaker,String text,String style)throws Exception{
 URL base=new URL(endpoint);String host=base.getHost();boolean local=host.matches("192\\.168\\.\\d{1,3}\\.\\d{1,3}|10\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}|172\\.(1[6-9]|2[0-9]|3[01])\\.\\d{1,3}\\.\\d{1,3}|127\\.0\\.0\\.1|localhost");
 if(!"https".equals(base.getProtocol())&&!(local&&"http".equals(base.getProtocol())))throw new IOException("Use HTTPS or a trusted private LAN IP.");
 return post(new URL(endpoint.replaceAll("/+$","")+"/v1/tts"),"Authorization","Bearer "+secret,new JSONObject().put("text",text).put("speaker",speaker).put("style",style).put("mode",mode==2?"design":"custom"));
 }
 String export(File f)throws Exception{String name="OKULTVoice4_"+System.currentTimeMillis()+".wav";ContentValues v=new ContentValues();v.put(MediaStore.Downloads.DISPLAY_NAME,name);v.put(MediaStore.Downloads.MIME_TYPE,"audio/wav");v.put(MediaStore.Downloads.RELATIVE_PATH,"Download/OKULTVoice");v.put(MediaStore.Downloads.IS_PENDING,1);ContentResolver r=getContentResolver();Uri uri=r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);if(uri==null)throw new IOException("Storage unavailable");try{try(InputStream i=new FileInputStream(f);OutputStream o=r.openOutputStream(uri)){if(o==null)throw new IOException("Storage unavailable");byte[] b=new byte[8192];int n;while((n=i.read(b))!=-1){if(canceled)throw new IOException("Cancelled");o.write(b,0,n);}}v.clear();v.put(MediaStore.Downloads.IS_PENDING,0);r.update(uri,v,null,null);return name;}catch(Exception e){r.delete(uri,null,null);throw e;}}
 @Override protected void onPause(){getPreferences(0).edit().putString("draft",script.getText().toString()).apply();super.onPause();}
 @Override protected void onDestroy(){canceled=true;HttpURLConnection c=connection;if(c!=null)c.disconnect();worker.shutdownNow();if(player!=null)player.release();super.onDestroy();}
}
