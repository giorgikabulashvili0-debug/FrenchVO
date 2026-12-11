"""Private companion service. Never expose the HTTP listener to the internet."""
import os, io, secrets, threading, gc
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
TOKEN=os.environ.get("OKULT_TOKEN")
if not TOKEN or len(TOKEN)<16:
    raise SystemExit("Set OKULT_TOKEN to a random secret of at least 16 characters")
LOCK=threading.Lock()
MODEL=None
KIND=None
def synthesize(req):
    global MODEL,KIND
    import torch, soundfile as sf
    from qwen_tts import Qwen3TTSModel
    text=req["text"]
    style=req["style"]
    kind=req["mode"]
    if kind not in ("custom","design") or not isinstance(text,str) or not 1<=len(text)<=1800 or not isinstance(style,str) or len(style)>2000:
        raise ValueError("Invalid request")
    speaker=req.get("speaker","Ryan").capitalize()
    if kind=="custom" and speaker not in ("Ryan","Aiden"):
        raise ValueError("Unknown speaker")
    with LOCK:
        if KIND!=kind or MODEL is None:
            MODEL=None
            gc.collect()
            if torch.cuda.is_available(): torch.cuda.empty_cache()
            device="cuda:0" if torch.cuda.is_available() else "cpu"
            dtype=torch.bfloat16 if torch.cuda.is_available() and torch.cuda.is_bf16_supported() else (torch.float16 if torch.cuda.is_available() else torch.float32)
            suffix="CustomVoice" if kind=="custom" else "VoiceDesign"
            MODEL=Qwen3TTSModel.from_pretrained("Qwen/Qwen3-TTS-12Hz-1.7B-"+suffix,device_map=device,dtype=dtype,attn_implementation="sdpa")
            KIND=kind
        if kind=="custom":
            wavs,sr=MODEL.generate_custom_voice(text=text,language="English",speaker=speaker,instruct=style)
        else:
            wavs,sr=MODEL.generate_voice_design(text=text,language="English",instruct="Mature American male historical documentary narrator, resonant clear mid-low voice. "+style)
        if sr!=24000: raise ValueError("Unexpected sample rate")
        out=io.BytesIO()
        sf.write(out,wavs[0],sr,format="WAV",subtype="PCM_16")
        return out.getvalue()
class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        if self.path!="/v1/tts": self.send_error(404);return
        if not secrets.compare_digest(self.headers.get("Authorization",""),"Bearer "+TOKEN): self.send_error(401);return
        try:
            n=int(self.headers.get("Content-Length","0"))
            if not 0<n<=50000: self.send_error(400);return
            body=json.loads(self.rfile.read(n))
            wav=synthesize(body)
            self.send_response(200);self.send_header("Content-Type","audio/wav");self.send_header("Content-Length",str(len(wav)));self.end_headers();self.wfile.write(wav)
        except (ValueError, KeyError, TypeError): self.send_error(400)
        except Exception as exc:
            print("Generation failed:",type(exc).__name__,flush=True)
            self.send_error(500)
if __name__=="__main__":
    ThreadingHTTPServer((os.environ.get("OKULT_HOST","127.0.0.1"),int(os.environ.get("OKULT_PORT","8765"))),Handler).serve_forever()
