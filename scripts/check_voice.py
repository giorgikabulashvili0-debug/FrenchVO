from pathlib import Path
import sherpa_onnx
import wave
root=Path('app/src/main/assets/ryan')
tts=sherpa_onnx.OfflineTts(sherpa_onnx.OfflineTtsConfig(model=sherpa_onnx.OfflineTtsModelConfig(vits=sherpa_onnx.OfflineTtsVitsModelConfig(model=str(root/'en_US-ryan-medium.onnx'),tokens=str(root/'tokens.txt'),data_dir=str(root/'espeak-ng-data')),num_threads=2)))
audio=tts.generate('The oldest written spells reveal a world in which words carried extraordinary power.',sid=0,speed=1.0)
assert len(audio.samples)>1000 and audio.sample_rate==22050
assert max(abs(float(x)) for x in audio.samples)>0.01
sherpa_onnx.write_wave('ryan_test.wav',audio.samples,audio.sample_rate)
with wave.open('ryan_test.wav','rb') as f:
    assert f.getnchannels()==1 and f.getnframes()>1000
print('American Ryan voice generated a nonempty WAV at 22050 Hz')
