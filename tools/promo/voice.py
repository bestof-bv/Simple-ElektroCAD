"""Dutch voice-over: speaks every sentence several ways and keeps the take that speech recognition understands best.

python3 voice.py nl_BE-rdh-medium.onnx sherpa-onnx-whisper-small [s1 ...]   (run in the work folder; pip: piper-tts sherpa-onnx numpy)
Voice: rdh (nl_BE) by r-dh, trained from scratch on a CC0 dataset, so free for advertising. s7 was picked by hand.
"""
import wave,glob,re,difflib,shutil,sys,numpy as np,sherpa_onnx
from piper_tts import PiperVoice, SynthesisConfig
v=PiperVoice.load(sys.argv[1]); d=sys.argv[2]+'/'
r=sherpa_onnx.OfflineRecognizer.from_whisper(encoder=d+'small-encoder.int8.onnx',decoder=d+'small-decoder.int8.onnx',tokens=d+'small-tokens.txt',language='nl',num_threads=2)
from variants import T  # id: (what must be heard, spoken variants)
norm=lambda s:re.sub(r'[^a-z0-9 ]','',s.lower().replace('ë','e')).replace(' ','')
for k,(want,vs) in T.items():
    if sys.argv[3:] and k not in sys.argv[3:]: continue
    best=[]
    for vi,t in enumerate(vs):
        for ls in (1.22,1.3):
            for ns in (.3,.45,.6):
                f=f'c_{k}_{vi}_{ls}_{ns}.wav'
                with wave.open(f,'wb') as w: v.synthesize_wav(t,w,syn_config=SynthesisConfig(length_scale=ls,noise_scale=ns,noise_w_scale=.6))
                w=wave.open(f);a=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768
                s=r.create_stream();s.accept_waveform(22050,a);r.decode_stream(s)
                best.append((difflib.SequenceMatcher(None,norm(want),norm(s.result.text)).ratio(),f,round(len(a)/22050,2),s.result.text))
    best.sort(reverse=True); print('##',k); [print(*b) for b in best[:3]]
    shutil.copy(best[0][1],f'{k}.wav')
