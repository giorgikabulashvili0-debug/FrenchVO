package com.okult.voice;
import java.io.*;
import java.util.*;
import java.nio.*;
final class StudioAudio {
 static List<String> split(String text,int limit) {
  List<String> result=new ArrayList<>();String rest=text.trim();
  while(rest.length()>limit){
   int end=-1;
   for(int i=limit-1;i>=Math.min(120,limit/2);i--)if(".!?".indexOf(rest.charAt(i))>=0 && Character.isWhitespace(rest.charAt(i+1))){end=i+1;break;}
   if(end<0)for(int i=limit-1;i>0;i--)if(Character.isWhitespace(rest.charAt(i))){end=i;break;}
   if(end<1)end=limit;
   if(Character.isHighSurrogate(rest.charAt(end-1)))end--;
   result.add(rest.substring(0,end).trim());rest=rest.substring(end).trim();
  }if(!rest.isEmpty())result.add(rest);return result;
 }
 static byte[] pcm(byte[] wav)throws IOException {
  if(wav.length<44||!tag(wav,0,"RIFF")||!tag(wav,8,"WAVE"))throw new IOException("Expected WAV audio");
  ByteBuffer b=ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
  boolean fmt=false;byte[] data=null;
  for(int p=12;p+8<=wav.length;){int n=b.getInt(p+4);long end=(long)p+8+n;if(n<0||end>wav.length)throw new IOException("Invalid WAV length");
   if(tag(wav,p,"fmt ")){if(n<16||b.getShort(p+8)!=1||b.getShort(p+10)!=1||b.getInt(p+12)!=24000||b.getShort(p+22)!=16)throw new IOException("Expected mono PCM16 24kHz");fmt=true;}
   if(tag(wav,p,"data"))data=Arrays.copyOfRange(wav,p+8,(int)end);
   p=(int)end+(n&1);
  }if(!fmt||data==null||data.length<4800||(data.length&1)!=0)throw new IOException("Empty or invalid PCM");return data;
 }
 private static boolean tag(byte[] b,int i,String s){if(i+s.length()>b.length)return false;for(int j=0;j<s.length();j++)if(b[i+j]!=(byte)s.charAt(j))return false;return true;}
 static void master(byte[] pcm){ // RMS-based speech gain + gentle compression, peak ceiling. Not a LUFS meter.
  ByteBuffer b=ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN);
  double sum=0;int active=0;
  for(int i=0;i<pcm.length;i+=2){double x=b.getShort(i)/32768.0;if(Math.abs(x)>0.015){sum+=x*x;active++;}}
  if(active==0)throw new IllegalArgumentException("Silent audio");
  double rms=Math.sqrt(sum/active),gain=Math.max(.5,Math.min(5,.16/rms));
  for(int i=0;i<pcm.length;i+=2){double x=b.getShort(i)/32768.0*gain,a=Math.abs(x);if(a>.45)a=.45+(a-.45)/3;double y=Math.copySign(Math.min(.89,a),x);b.putShort(i,(short)Math.round(y*32767));}
 }
 static void finish(RandomAccessFile f)throws IOException{int n=(int)(f.length()-44);if(n<=0)throw new IOException("Empty audio");f.seek(0);f.writeBytes("RIFF");le(f,n+36,4);f.writeBytes("WAVEfmt ");le(f,16,4);le(f,1,2);le(f,1,2);le(f,24000,4);le(f,48000,4);le(f,2,2);le(f,16,2);f.writeBytes("data");le(f,n,4);}
 private static void le(RandomAccessFile f,int x,int n)throws IOException{for(int i=0;i<n;i++)f.write(x>>>(8*i));}
}
