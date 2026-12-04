package com.okult.voice;
import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;
import android.widget.EditText;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class NarrationDeviceTest {
    @Test public void shortAndLongNarrationExports() throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            generate(scenario, "Before the first libraries were built, people recorded words on clay.", 240000, 1);
            String[] lines = {
              "Ancient archives preserve an extraordinary record of human experience. Scholars consider the words, the language, and the historical context.",
              "The tablet's meaning remains uncertain. Its surviving inscriptions contain names, numbers, and unfamiliar expressions.",
              "What did the writer intend? The evidence does not offer a complete answer, but it does provide a remarkable glimpse of the past.",
              "Writing preserves information for generations. In the third millennium BCE, people recorded knowledge in many different forms.",
              "A spoken formula disappears when the voice falls silent. A written record survives its speaker, and can be studied centuries later.",
              "Consider the difference between myth and history. The ancient stories reveal a complex relationship between memory and cultural traditions."
            };
            StringBuilder longText = new StringBuilder();
            while(longText.length() < 8500) {
                for (String line : lines) longText.append(line).append("\n\n");
            }
            generate(scenario,longText.toString(), 1800000, 420);
        }
    }
    private void generate(ActivityScenario<MainActivity> scenario, String script, long timeout, int minSeconds) throws Exception {
        scenario.onActivity(a -> {
            ((EditText)a.findViewById(R.id.textInput)).setText(script);
            a.findViewById(R.id.saveButton).performClick();
            a.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        });
        long end = System.currentTimeMillis() + timeout;
        AtomicReference<String> status = new AtomicReference<>("");
        while(System.currentTimeMillis() < end) {
            scenario.onActivity(a -> status.set(((TextView)a.findViewById(R.id.statusText)).getText().toString()));
            String s = status.get();
            if(s.startsWith("Error:") || s.startsWith("Previous generation stopped")) fail(s);
            if(s.startsWith("Saved: Downloads/OKULTVoice/")) {
                String filename=s.substring(s.lastIndexOf('/')+1);
                ContentResolver r=InstrumentationRegistry.getInstrumentation().getTargetContext().getContentResolver();
                try(Cursor c=r.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI,new String[]{"_id","_size"},"_display_name=?",new String[]{filename},null)){
                    assertNotNull(c); assertTrue(c.moveToFirst());
                    long size=c.getLong(1);
                    assertTrue("WAV duration too short: "+size,size >= 44L+24000L*2*minSeconds);
                    Uri uri=android.content.ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI,c.getLong(0));
                    try(InputStream in=r.openInputStream(uri)){
                        assertNotNull(in);byte[] head=new byte[44];int n=0;while(n<44){int k=in.read(head,n,44-n);assertTrue(k>0);n+=k;}
                        assertEquals("RIFF",new String(head,0,4,java.nio.charset.StandardCharsets.US_ASCII));
                        assertEquals("WAVE",new String(head,8,4,java.nio.charset.StandardCharsets.US_ASCII));
                    }
                }
                return;
            }
            Thread.sleep(1000);
        }
        fail("Timed out. Last status: "+status.get());
    }
}
