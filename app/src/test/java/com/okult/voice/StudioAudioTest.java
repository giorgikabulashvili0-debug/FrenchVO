package com.okult.voice;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.nio.*;
import java.util.*;
public class StudioAudioTest{
 @Test public void roundTrip()throws Exception{
 File f=File.createTempFile("studio",".wav");try{byte[] pcm=new byte[48000];ByteBuffer b=ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN);for(int i=0;i<24000;i++)b.putShort((short)(Math.sin(i*.1)*1000));StudioAudio.master(pcm);try(RandomAccessFile r=new RandomAccessFile(f,"rw")){r.write(new byte[44]);r.write(pcm);StudioAudio.finish(r);}assertArrayEquals(pcm,StudioAudio.pcm(java.nio.file.Files.readAllBytes(f.toPath())));}finally{f.delete();}
 }
 @Test public void splitPreservesWords(){String t=String.join(" ",Collections.nCopies(300,"The archive holds a mystery."));List<String> x=StudioAudio.split(t,750);assertEquals(t,String.join(" ",x));for(String part:x)assertTrue(part.length()<=750);}
 @Test(expected=IOException.class) public void rejectsInvalid()throws Exception{StudioAudio.pcm(new byte[100]);}
}
