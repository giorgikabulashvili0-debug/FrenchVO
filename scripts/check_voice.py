from pathlib import Path
import sherpa_onnx
import wave
root=Path('app/src/main/assets/kokoro')
tts=sherpa_onnx.OfflineTts(sherpa_onnx.OfflineTtsConfig(model=sherpa_onnx.OfflineTtsModelConfig(kokoro=sherpa_onnx.OfflineTtsKokoroModelConfig(model=str(root/'model.int8.onnx'),voices=str(root/'voices.bin'),tokens=str(root/'tokens.txt'),data_dir=str(root/'espeak-ng-data'),lexicon=str(root/'lexicon-us-en.txt')),num_threads=1)))
out=Path('voice-samples');out.mkdir(exist_ok=True)
text="Long before the first libraries were built, words were carved into clay. Their meaning is still a mystery. What did those words reveal? And why did their authors choose to preserve them?"
for name,sid in [('Onyx',17),('Michael',16),('Fenrir',14),('Echo',12),('Eric',13),('Adam',11),('Heart',3),('Nova',7)]:
    audio=tts.generate(text,sid=sid,speed=.94)
    assert len(audio.samples)>1000 and audio.sample_rate==24000
    assert max(abs(float(x)) for x in audio.samples)>0.01
    sherpa_onnx.write_wave(str(out/(name+'.wav')),audio.samples,audio.sample_rate)
    with wave.open(str(out/(name+'.wav')),'rb') as f: assert f.getnchannels()==1 and f.getnframes()>1000
    print(name, 'verified',len(audio.samples)/audio.sample_rate,'seconds')
