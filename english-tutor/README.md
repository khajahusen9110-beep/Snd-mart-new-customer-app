# English tutor: AI voice calls for the English speaking app

```
App "Call Meera" -> Supabase function english-tutor-token (checks minutes, gives a LiveKit token)
                 -> LiveKit room -> agent/tutor.py (Sarvam STT -> Sarvam LLM -> Sarvam TTS)
                 -> correction cards back to the app; call + mistakes saved in Supabase
```

If the tutor is not switched on (or the phone is offline / not logged in), the app falls back to
"Practice mode": the phone's own voice and speech recognition with scripted topics.

## Parts

| Part | File | Where it runs |
| --- | --- | --- |
| Voice agent | `english-tutor/agent/tutor.py` | LiveKit Cloud agents (or any always-on server) |
| Token function | `supabase/functions/english-tutor-token` | Sndmart Supabase edge functions |
| Tables | `supabase/migrations/20261222080000_english_tutor.sql` | Sndmart Supabase |
| App side | `app/src/main/java/com/example/english/voice/LiveTutor.kt` | Android app |

## Switching it on (each step waits for the owner's yes; keys are the owner's to paste)

1. Apply the migration `20261222080000_english_tutor.sql` (tables `en_learners`, `en_calls`, `en_mistakes`).
2. Supabase > Edge Functions > Secrets: `LIVEKIT_URL`, `LIVEKIT_API_KEY`, `LIVEKIT_API_SECRET`
   (the LiveKit project you already made). Deploy `english-tutor-token` with JWT check on.
3. Sarvam API key (dashboard.sarvam.ai).
4. Run the agent with `agent/.env` filled from `.env.example`:
   ```
   cd english-tutor/agent
   pip install -r requirements.txt
   python tutor.py download-files   # turn detector model, once
   python tutor.py start
   ```
   or deploy it to LiveKit Cloud agents (`lk agent create` in this folder), with the same env values as secrets.

## Costs (from the research doc, Dec 2026)

About Rs 1.6 to 2.5 per AI minute (Sarvam STT + LLM + TTS + LiveKit). Free plan: 3 minutes a day
(`FREE_SECONDS_PER_DAY`, default 180). Paid minutes live in `en_learners.paid_seconds_left` and are
written only by the server; payments are not built yet.

## Tutor behaviour

- Speaks at the learner's level (7 levels), 1-2 short sentences, one question at a time, never interrupts.
- Speech is transcribed in Sarvam "codemix" mode, so English words stay English and home-language words
  come in their own script.
- At most one correction per turn, shown as a "Better way to say it" card (topic `tutor.correction`) with
  a one-line reason in the learner's language. Speaks only English aloud.
- Brings back up to 5 mistakes from the notebook until they are said right.
- Ends kindly when the day's minutes run out.
- Voices: Sarvam Bulbul v4 Flash `aparna_en_edtech` (Meera) and `kalpit_en_edtech` (Arjun).
