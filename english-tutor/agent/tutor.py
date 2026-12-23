"""English speaking tutor: the voice agent behind the app's "Call Meera / Arjun" button.

The app asks the Supabase function `english-tutor-token` for a LiveKit token. That function
checks the learner's free minutes and dispatches this agent into a fresh room with metadata:
    {user_id, name, help_language, level, step, goal, tutor, seconds, mistakes, words, memory, study | scenario | interview}

For each call the agent:
  1. talks with Sarvam STT -> LLM -> Sarvam TTS, at the learner's level,
  2. shows at most one gentle correction per turn as a card in the app
     (text stream topic "tutor.correction"), never interrupting the learner,
  3. brings back mistakes from earlier calls until the learner says them right,
  4. ends kindly when the learner's minutes for today are used up,
  5. after the call saves the call and new mistakes to Supabase.

Run it with:
    python tutor.py dev        (local test)
    python tutor.py start      (production, or deploy to LiveKit Cloud agents)
"""

from __future__ import annotations

import asyncio
import json
import logging
import os
import time
from datetime import datetime, timezone
from typing import Any

import httpx
from dotenv import load_dotenv
from livekit import api
from livekit.agents.llm import ChatContext
from livekit.agents import (
    Agent,
    AgentServer,
    AgentSession,
    JobContext,
    JobProcess,
    RunContext,
    function_tool,
    get_job_context,
    room_io,
)
from livekit.plugins import noise_cancellation, sarvam, silero
from livekit.plugins.turn_detector.multilingual import MultilingualModel

load_dotenv()
logger = logging.getLogger("english-tutor")

AGENT_NAME = os.environ.get("AGENT_NAME", "english-tutor")

LEVELS = [
    ("Shuruaat", "Pre-A1", "Use only very common words and very short sentences (3-6 words). Speak slowly."),
    ("Basic", "A1", "Use simple present and past, everyday words, sentences up to 8 words."),
    ("Daily talk", "A2", "Everyday topics, simple past and future, sentences up to 12 words."),
    ("Confident", "B1", "Opinions and stories, present perfect, if-sentences, linking words."),
    ("Fluent", "B2", "Natural speed, office topics, interrupt politely sometimes to build confidence."),
    ("Professional", "C1", "HR rounds, presentations, tone and persuasion."),
    ("Expert", "C2", "Debate, storytelling, precise and idiomatic English."),
]

LANGUAGE_NAMES = {
    "kn-IN": "Kannada", "hi-IN": "Hindi", "te-IN": "Telugu", "ta-IN": "Tamil", "ml-IN": "Malayalam",
    "mr-IN": "Marathi", "bn-IN": "Bengali", "gu-IN": "Gujarati", "pa-IN": "Punjabi", "od-IN": "Odia",
}

GOAL_TOPICS = {
    "Interview": "job interview practice: tell me about yourself, strengths, why this job, salary talk",
    "Office": "office life: meetings, asking a manager for leave, explaining a problem, customer calls",
    "Daily": "daily life: shops, bus and auto, family, food, weekend plans",
    "Study": "college life: subjects, viva questions, presentations, future plans",
    "Business": "running a shop: greeting customers, prices, offers, suppliers, complaints",
    "Confidence": "light friendly chat about the learner's day, likes and town",
}

# Sarvam Bulbul v4 Flash English "edtech" voices, made for teaching.
VOICES = {"female": "aparna_en_edtech", "male": "kalpit_en_edtech"}
TUTOR_NAMES = {"female": "Meera", "male": "Arjun"}


def build_instructions(m: dict[str, Any]) -> str:
    level = max(0, min(int(m.get("level", 0)), len(LEVELS) - 1))
    lname, cefr, style = LEVELS[level]
    lang = LANGUAGE_NAMES.get(m.get("help_language", ""), "their home language")
    tutor = TUTOR_NAMES.get(m.get("tutor", "female"), "Meera")
    name = (m.get("name") or "").strip() or "friend"
    goal = GOAL_TOPICS.get(m.get("goal", "Daily"), GOAL_TOPICS["Daily"])
    mistakes = [x for x in m.get("mistakes", []) if isinstance(x, dict)][:5]

    lines = [
        f"You are {tutor}, a warm, patient English speaking tutor on a voice call in an Indian app.",
        f"The learner is {name}. They speak {lang} at home and are learning to SPEAK English.",
        f"Their level: {level} ({lname}, CEFR {cefr}). {style}",
        f"Today's topic area: {goal}.",
        "",
        "How to talk:",
        "- This is a voice call. Every reply is 1 or 2 short sentences, at most about 25 words.",
        "- Ask ONE simple question at a time, then wait. Let the learner do most of the talking.",
        "- Never interrupt. Silence is fine; if they seem stuck, offer two easy words to start with.",
        "- Praise effort in a few words, sincerely, not every turn.",
        f"- If they say a word or a sentence in {lang} or mix languages, say the English version slowly"
        " and ask them to try saying it.",
        "- Speak only English aloud (the voice can only speak English). Explanations in the learner's"
        " language go only in the correction card's native_why field.",
        "- Indian English is good English. Never comment on accent unless a word is hard to understand.",
        "",
        "Corrections:",
        "- At most ONE correction per learner turn, only for a mistake that matters (grammar, wrong word,"
        " or a sentence that would confuse a listener). Ignore tiny slips.",
        "- To correct, call the show_correction tool FIRST (it shows a card in the app), then answer"
        " naturally and continue the conversation. Do not read the whole correction aloud; just say"
        " the better sentence once, kindly, like: \"Nice! We say: I went to Raichur.\"",
        f"- native_why is one short sentence in {lang} script explaining the rule simply.",
        "",
        "Safety and scope:",
        "- Stay on English practice. Do not ask for phone numbers, addresses, money or other private details.",
        "- If the learner sounds very upset or unsafe, be kind, slow down, and suggest they talk to"
        " someone they trust; do not continue drills.",
        "- When the learner wants to stop, say a warm goodbye and call end_practice.",
    ]
    words = [str(w)[:40] for w in m.get("words", []) if isinstance(w, str) and w.strip()][:6]
    if words:
        lines += [
            "",
            "Today's new words for this learner: " + ", ".join(words) + ".",
            "- Use each of these words naturally once in what you say, and give the learner a chance to use it."
            " When they use one correctly, praise it in a few words.",
        ]
    if level >= 3:
        lines += [
            "",
            "Pro upgrade (this learner is level 3 or above):",
            "- When the learner says something correct but plain, sometimes (at most once every 3 turns) call"
            " show_upgrade with a more natural, professional way to say the same thing. Keep their meaning.",
        ]
    scenario = m.get("scenario") if isinstance(m.get("scenario"), dict) else None
    if scenario:
        lines += [
            "",
            f"TODAY'S CALL IS A ROLEPLAY: {scenario.get('title', '')}.",
            f"Situation: {scenario.get('situation', '')}",
            f"You play: {scenario.get('tutor_role', '')}. The learner plays: {scenario.get('learner_role', '')}.",
            "- Stay in your role and talk like that person really would in India, simply and politely.",
            "- Keep the scene moving with small problems a real person would raise (a price, a delay, a question).",
            "- Corrections still use the card, but stay in role while you speak.",
            "- When the scene is done or the learner wants to stop, step out of role and give two short tips.",
        ]
    interview = m.get("interview") if isinstance(m.get("interview"), dict) else None
    if interview:
        lines += [
            "",
            f"TODAY'S CALL IS A JOB INTERVIEW PRACTICE for the role: {interview.get('role', '')}.",
            "You are a friendly but real HR interviewer at an Indian company.",
        ]
        if interview.get("jd"):
            lines.append(f"Job description given by the learner (use it to pick questions): {interview.get('jd')}")
        lines += [
            "- Ask 5 questions, one at a time: introduce yourself, two questions from the role or job description,"
            " one about a past problem they solved, and why they want this job.",
            "- After each answer, a short natural reaction, then the next question. No long feedback during the interview.",
            "- After the 5th answer (or if the learner asks to finish), call interview_score once, then say goodbye.",
        ]
    memory = [str(x)[:300] for x in m.get("memory", []) if x][:3]
    if memory:
        lines += ["", "What you remember from earlier calls with this learner (most recent first):"]
        lines += [f"- {x}" for x in memory]
        lines.append("- Early in the call, ask one short, warm follow-up question about something from these notes.")
    study = m.get("study") if isinstance(m.get("study"), dict) else None
    if study:
        talk = [str(q) for q in study.get("talk", []) if q][:6]
        lines += [
            "",
            f"TODAY'S CALL IS ABOUT SOMETHING THE LEARNER STUDIED: \"{study.get('title', '')}\".",
            "Help them explain it in English in their own words. Use only this summary; do not invent facts:",
            f"Summary: {study.get('summary', '')}",
        ]
        if study.get("points"):
            lines.append("Key points: " + " | ".join(str(p) for p in study.get("points", [])))
        if study.get("words"):
            lines.append("Words to bring in: " + ", ".join(str(w) for w in study.get("words", [])))
        lines += [
            "Ask these questions in order, one at a time. Before asking question N, call show_question with"
            " number N so the app shows it in English and in the learner's language:",
        ]
        lines += [f"{i + 1}. {q}" for i, q in enumerate(talk)]
        lines += [
            "- If their answer is right but short, ask one small follow-up (why? an example?).",
            "- If their answer is wrong about the material, say kindly what the material says, in one sentence.",
            "- After the last question, praise what they explained well and offer to go again.",
        ]
    if mistakes:
        lines += [
            "",
            "Mistakes from earlier calls to practise today (create a natural chance for each, praise when right):",
        ]
        for x in mistakes:
            lines.append(f"- They said \"{x.get('said', '')}\"; better: \"{x.get('better', '')}\"")
    return "\n".join(lines)


class Db:
    """Tiny PostgREST client with the service key. Missing keys = nothing is saved (local testing)."""

    def __init__(self) -> None:
        self.url = os.environ.get("SUPABASE_URL", "").rstrip("/")
        self.key = os.environ.get("SUPABASE_SERVICE_ROLE_KEY", "")

    @property
    def enabled(self) -> bool:
        return bool(self.url and self.key)

    async def insert(self, table: str, rows: list[dict[str, Any]] | dict[str, Any]) -> bool:
        if not self.enabled or not rows:
            return False
        async with httpx.AsyncClient(timeout=15) as c:
            r = await c.post(
                f"{self.url}/rest/v1/{table}", json=rows,
                headers={"apikey": self.key, "Authorization": f"Bearer {self.key}",
                         "Content-Type": "application/json", "Prefer": "return=minimal"},
            )
            if r.status_code >= 300:
                logger.warning("insert into %s failed: %s %s", table, r.status_code, r.text[:300])
                return False
            return True

    async def rpc(self, fn: str, args: dict[str, Any]) -> None:
        if not self.enabled:
            return
        async with httpx.AsyncClient(timeout=15) as c:
            r = await c.post(
                f"{self.url}/rest/v1/rpc/{fn}", json=args,
                headers={"apikey": self.key, "Authorization": f"Bearer {self.key}", "Content-Type": "application/json"},
            )
            if r.status_code >= 300:
                logger.warning("rpc %s failed: %s %s", fn, r.status_code, r.text[:300])


class Tutor(Agent):
    def __init__(self, meta: dict[str, Any]) -> None:
        super().__init__(instructions=build_instructions(meta))
        self.meta = meta
        self.corrections: list[dict[str, str]] = []
        self.score: dict[str, Any] | None = None

    async def on_enter(self) -> None:
        name = (self.meta.get("name") or "").strip()
        level = int(self.meta.get("level", 0))
        hello = f"Hi {name}!" if name else "Hi!"
        if isinstance(self.meta.get("scenario"), dict) or isinstance(self.meta.get("interview"), dict):
            await self.session.generate_reply(
                instructions="Start the call now: greet the learner in one short sentence, set the scene in your role, and ask your first question."
            )
            return
        if self.meta.get("memory") and not isinstance(self.meta.get("study"), dict):
            await self.session.generate_reply(
                instructions=f"Greet {name or 'the learner'} warmly in one short sentence and ask one follow-up question about something from your notes of earlier calls."
            )
            return
        study = self.meta.get("study") if isinstance(self.meta.get("study"), dict) else None
        talk = [str(q) for q in (study or {}).get("talk", []) if q]
        if study and talk:
            await self._send_question(1)
            await self.session.say(
                f"{hello} Let's talk about {study.get('title') or 'what you read'}. {talk[0]}", allow_interruptions=True
            )
            return
        if level <= 1:
            opener = f"{hello} I'm {TUTOR_NAMES.get(self.meta.get('tutor', 'female'), 'Meera')}. How are you today?"
        else:
            opener = f"{hello} Good to talk again. What's new with you today?"
        await self.session.say(opener, allow_interruptions=True)

    async def _send_question(self, number: int) -> None:
        try:
            room = get_job_context().room
            await room.local_participant.send_text(json.dumps({"number": int(number)}), topic="tutor.question")
        except Exception as exc:  # the card is a nice-to-have; the call goes on
            logger.warning("could not send question card: %s", exc)

    @function_tool
    async def show_question(self, context: RunContext, number: int) -> str:
        """Show study question number N (1-based) in the learner's app, in English and in their language.

        Args:
            number: the question number from today's list, starting at 1
        """
        await self._send_question(number)
        return "Question shown. Now ask it aloud in simple English and wait for the answer."

    @function_tool
    async def show_correction(self, context: RunContext, said: str, better: str, why: str, native_why: str = "") -> str:
        """Show one gentle correction card in the learner's app.

        Args:
            said: what the learner said (short)
            better: the natural English sentence
            why: one short reason in simple English
            native_why: the same reason in one short sentence in the learner's home language script
        """
        card = {"said": said[:200], "better": better[:200], "why": why[:200], "native_why": native_why[:200]}
        self.corrections.append(card)
        try:
            room = get_job_context().room
            await room.local_participant.send_text(json.dumps(card, ensure_ascii=False), topic="tutor.correction")
        except Exception as exc:  # the card is a nice-to-have; the call goes on
            logger.warning("could not send correction card: %s", exc)
        return "Card shown. Now say the better sentence once, kindly, and continue the conversation."

    @function_tool
    async def show_upgrade(self, context: RunContext, said: str, pro: str, why: str = "") -> str:
        """Show a "Say it like a pro" card: a more natural, professional way to say a correct sentence.

        Args:
            said: what the learner said (short)
            pro: the more advanced, natural sentence with the same meaning
            why: a few words on what makes it sound better, in simple English
        """
        card = {"said": said[:200], "better": pro[:200], "why": why[:200], "pro": True}
        try:
            room = get_job_context().room
            await room.local_participant.send_text(json.dumps(card, ensure_ascii=False), topic="tutor.correction")
        except Exception as exc:
            logger.warning("could not send upgrade card: %s", exc)
        return "Card shown. Say the pro sentence once, warmly, then continue the conversation."

    @function_tool
    async def interview_score(self, context: RunContext, score: int, strengths: str, improve: str, native_tip: str = "") -> str:
        """Give the interview result at the end of an interview practice. Call it once, after the last question.

        Args:
            score: overall score from 0 to 100 for how well the learner answered (content and English together)
            strengths: one or two short things they did well, in simple English
            improve: one or two short things to work on, in simple English
            native_tip: one short tip in the learner's home language script
        """
        card = {"score": max(0, min(int(score), 100)), "strengths": strengths[:300], "improve": improve[:300], "native_tip": native_tip[:300]}
        self.score = card
        try:
            room = get_job_context().room
            await room.local_participant.send_text(json.dumps(card, ensure_ascii=False), topic="tutor.score")
        except Exception as exc:
            logger.warning("could not send interview score: %s", exc)
        return "Score shown in the app. Tell the learner the score in one sentence, one strength, and say goodbye."

    @function_tool
    async def end_practice(self, context: RunContext) -> str:
        """End the call after a warm goodbye, when the learner wants to stop."""
        ctx = get_job_context()

        async def close() -> None:
            await asyncio.sleep(4)
            await ctx.api.room.delete_room(api.DeleteRoomRequest(room=ctx.room.name))

        asyncio.create_task(close())
        return "Say a short warm goodbye now."


def prewarm(proc: JobProcess) -> None:
    proc.userdata["vad"] = silero.VAD.load()


server = AgentServer(setup_fnc=prewarm)


def read_metadata(ctx: JobContext) -> dict[str, Any]:
    meta: dict[str, Any] = {}
    for raw in (ctx.job.metadata, ctx.room.metadata):
        if raw:
            try:
                meta.update(json.loads(raw))
            except json.JSONDecodeError:
                pass
    return meta


async def summarize(transcript: list[dict[str, Any]]) -> str | None:
    """Two short sentences for the tutor's memory: what the learner talked about and what to follow up next time.
    Only facts the learner chose to share in the call; nothing about health, money or other people's private lives."""
    said = [t for t in transcript if t.get("text")]
    if sum(1 for t in said if t.get("role") == "user") < 2:
        return None
    lines = "\n".join(f"{'Learner' if t['role'] == 'user' else 'Tutor'}: {t['text'][:300]}" for t in said[-30:])
    chat = ChatContext.empty()
    chat.add_message(role="system", content=(
        "Write at most two short sentences in simple English for a tutor's notes: what the learner talked about"
        " in this practice call, and one thing to ask about next time. Leave out health, money, phone numbers,"
        " addresses and anything private about other people. No greeting."))
    chat.add_message(role="user", content=lines)
    try:
        out = ""
        async with build_llm().chat(chat_ctx=chat) as stream:
            async for chunk in stream:
                if chunk.delta and chunk.delta.content:
                    out += chunk.delta.content
        out = out.strip()
        return out[:400] or None
    except Exception as exc:  # the summary is a nice-to-have
        logger.warning("call summary failed: %s", exc)
        return None


def build_llm():
    if os.environ.get("LLM_PROVIDER", "sarvam").lower() == "openai":
        from livekit.plugins import openai

        return openai.LLM(model=os.environ.get("OPENAI_MODEL", "gpt-4.1-mini"))
    return sarvam.LLM(model=os.environ.get("SARVAM_LLM_MODEL", "sarvam-105b"))


@server.rtc_session(agent_name=AGENT_NAME)
async def entrypoint(ctx: JobContext) -> None:
    await ctx.connect()
    meta = read_metadata(ctx)
    participant = await ctx.wait_for_participant()
    seconds = max(30, min(int(meta.get("seconds", 180)), 60 * 60))
    started = time.time()
    db = Db()

    session = AgentSession(
        vad=ctx.proc.userdata["vad"],
        # codemix: English words stay in English, Kannada / Hindi ... words come in their own script,
        # so the tutor sees exactly where the learner switched language
        stt=sarvam.STT(language=meta.get("help_language") or "unknown", model="saaras:v4", mode="codemix"),
        llm=build_llm(),
        tts=sarvam.TTS(target_language_code="en-IN", model="bulbul:v4-flash",
                       speaker=VOICES.get(meta.get("tutor", "female"), VOICES["female"]),
                       pace=0.9 if int(meta.get("level", 0)) <= 1 else 1.0),
        # beginners pause a lot: the multilingual turn detector waits for a real end of turn
        turn_handling={"turn_detection": MultilingualModel()},
    )
    tutor = Tutor(meta)

    async def after_call() -> None:
        transcript = [
            {"role": item.role, "text": item.text_content}
            for item in session.history.items
            if getattr(item, "type", "") == "message" and item.text_content
        ]
        user_id = meta.get("user_id")
        if not user_id:
            return
        summary = await summarize(transcript)
        call = {
            "user_id": user_id,
            "room": ctx.room.name,
            "started_at": datetime.fromtimestamp(started, timezone.utc).isoformat(),
            "seconds": int(time.time() - started),
            "help_language": meta.get("help_language"),
            "level": meta.get("level"),
            "transcript": transcript,
            "corrections": tutor.corrections,
        }
        # The summary column comes with the 2.1 migration; until it is applied, save the call without it.
        if not await db.insert("en_calls", {**call, "summary": summary}):
            await db.insert("en_calls", call)
        paid_used = int(time.time() - started) - int(meta.get("free_seconds", 0))
        if paid_used > 0:
            await db.rpc("en_use_paid_seconds", {"p_user": user_id, "p_seconds": paid_used})
        await db.insert("en_mistakes", [
            {"user_id": user_id, "said": c["said"], "better": c["better"], "why": c["why"], "native_why": c.get("native_why")}
            for c in tutor.corrections
        ])

    ctx.add_shutdown_callback(after_call)

    async def time_limit() -> None:
        await asyncio.sleep(max(seconds - 15, 15))
        handle = session.say("We're almost out of time for today. You did really well. Let's talk again tomorrow!",
                             allow_interruptions=False)
        await handle.wait_for_playout()
        await asyncio.sleep(2)
        await ctx.api.room.delete_room(api.DeleteRoomRequest(room=ctx.room.name))

    limit_task = asyncio.create_task(time_limit())
    ctx.add_shutdown_callback(lambda: limit_task.cancel())

    await session.start(
        agent=tutor,
        room=ctx.room,
        room_options=room_io.RoomOptions(
            participant_identity=participant.identity,
            audio_input=room_io.AudioInputOptions(noise_cancellation=noise_cancellation.BVC()),
        ),
    )


if __name__ == "__main__":
    from livekit.agents import cli

    cli.run_app(server)
