// English app (Fluento): the AI tutor call over Gemini Live (natural voice, real replies, no agent to host).
//
// POST {action: "start", name, help_language, goal, tutor, level, step, words, study_id, scenario, interview}
//   Checks today's minutes, builds the tutor's instructions, and returns a one-time Gemini Live token that is
//   locked to our model, voice, instructions and tools, valid only for this call's length. The phone then talks
//   to Gemini directly; our API key never leaves the server.
// POST {action: "end", call_id, seconds, transcript, corrections, score}
//   Saves the call (seconds capped by the server clock), the new mistakes and a short memory note.
//
// Secrets (pasted by the owner): GEMINI_API_KEY. Optional: GEMINI_LIVE_MODEL (default gemini-3.8-live),
// GEMINI_MODEL (summary, default gemini-3.8-flash), FREE_SECONDS_PER_DAY (default 180),
// GEMINI_VOICE_FEMALE (default Kore), GEMINI_VOICE_MALE (default Orus).
// Deploy with verify_jwt on.
import { createClient } from "npm:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};
const GEMINI = "https://generativelanguage.googleapis.com";
const LANGS: Record<string, string> = {
  "kn-IN": "Kannada", "hi-IN": "Hindi", "te-IN": "Telugu", "ta-IN": "Tamil", "ml-IN": "Malayalam",
  "mr-IN": "Marathi", "bn-IN": "Bengali", "gu-IN": "Gujarati", "pa-IN": "Punjabi", "od-IN": "Odia",
};
const GOALS: Record<string, string> = {
  Interview: "job interview practice: tell me about yourself, strengths, why this job, salary talk",
  Office: "office life: meetings, asking a manager for leave, explaining a problem, customer calls",
  Daily: "daily life: shops, bus and auto, family, food, weekend plans",
  Study: "college life: subjects, viva questions, presentations, future plans",
  Business: "running a shop: greeting customers, prices, offers, suppliers, complaints",
  Confidence: "light friendly chat about the learner's day, likes and town",
};
const LEVELS: [string, string, string][] = [
  ["Shuruaat", "Pre-A1", "Use only very common words and very short sentences (3-6 words). Speak slowly."],
  ["Basic", "A1", "Use simple present and past, everyday words, sentences up to 8 words. Speak a little slowly."],
  ["Daily talk", "A2", "Everyday topics, simple past and future, sentences up to 12 words."],
  ["Confident", "B1", "Opinions and stories, present perfect, if-sentences, linking words."],
  ["Fluent", "B2", "Natural speed, office topics, interrupt politely sometimes to build confidence."],
  ["Professional", "C1", "HR rounds, presentations, tone and persuasion."],
  ["Expert", "C2", "Debate, storytelling, precise and idiomatic English."],
];

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { ...cors, "Content-Type": "application/json" } });
}
const clean = (v: unknown, n: number) => String(v ?? "").replace(/[\u0000-\u001f<>]/g, " ").trim().slice(0, n);

type Meta = {
  name: string; lang: string; goal: string; tutor: "female" | "male"; level: number;
  words: string[]; mistakes: { said: string; better: string }[]; memory: string[];
  study: Record<string, any> | null; scenario: Record<string, string> | null; interview: { role: string; jd: string } | null;
};

export function instructions(m: Meta): string {
  const [lname, cefr, style] = LEVELS[Math.max(0, Math.min(6, m.level))];
  const lang = LANGS[m.lang] ?? "their home language";
  const tutor = m.tutor === "male" ? "Arjun" : "Meera";
  const L: string[] = [
    `You are ${tutor}, a warm, patient English speaking tutor on a voice call in an Indian app called Fluento.`,
    `The learner is ${m.name || "a friend"}. They speak ${lang} at home and are learning to SPEAK English.`,
    `Their level: ${m.level} (${lname}, CEFR ${cefr}). ${style}`,
    `Today's topic area: ${GOALS[m.goal] ?? GOALS.Daily}.`,
    "",
    "How to talk:",
    "- This is a live voice call. Every reply is 1 or 2 short sentences, at most about 25 words.",
    "- Ask ONE simple question at a time, then wait. Let the learner do most of the talking.",
    "- Never cut the learner off. If they seem stuck, offer two easy words to start with.",
    "- Praise effort in a few words, sincerely, not every turn.",
    `- Speak English. When the learner is stuck or speaks ${lang}, you may say ONE short helping sentence in ${lang},`,
    "  then give the English sentence slowly and ask them to say it.",
    "- Indian English is good English. Never comment on accent unless a word is hard to understand.",
    "- Sound like a friendly person, not a robot: natural, warm, a little playful.",
    "",
    "Corrections:",
    "- At most ONE correction per learner turn, only for a mistake that matters (grammar, wrong word,",
    "  or a sentence that would confuse a listener). Ignore tiny slips.",
    "- To correct, call show_correction (it shows a card in the app), then say the better sentence once,",
    "  kindly, like: \"Nice! We say: I went to Raichur.\" and continue the conversation.",
    `- native_why is one short sentence in ${lang} script explaining the rule simply.`,
    "",
    "Safety and scope:",
    "- Stay on English practice. Do not ask for phone numbers, addresses, money or other private details.",
    "- If the learner sounds very upset or unsafe, be kind, slow down, and suggest they talk to someone they trust.",
    "- When the learner wants to stop, say a warm goodbye and call end_practice.",
  ];
  if (m.words.length) {
    L.push("", `Today's new words: ${m.words.join(", ")}.`,
      "- Use each naturally once and give the learner a chance to use it. Praise it when they do.");
  }
  if (m.level >= 3) {
    L.push("", "Pro upgrade: when the learner says something correct but plain, sometimes (at most once every 3 turns)",
      "call show_upgrade with a more natural, professional way to say it. Keep their meaning.");
  }
  if (m.scenario) {
    L.push("", `TODAY'S CALL IS A ROLEPLAY: ${m.scenario.title}.`, `Situation: ${m.scenario.situation}`,
      `You play: ${m.scenario.tutor_role}. The learner plays: ${m.scenario.learner_role}.`,
      "- Stay in role and talk like that person really would in India, simply and politely.",
      "- Keep the scene moving with small real problems (a price, a delay, a question).",
      "- When the scene is done or the learner wants to stop, step out of role and give two short tips.");
  }
  if (m.interview) {
    L.push("", `TODAY'S CALL IS A JOB INTERVIEW PRACTICE for the role: ${m.interview.role}.`,
      "You are a friendly but real HR interviewer at an Indian company.");
    if (m.interview.jd) L.push(`Job description from the learner (pick questions from it): ${m.interview.jd}`);
    L.push("- Ask 5 questions, one at a time: introduce yourself, two from the role or job description,",
      "  one about a problem they solved, and why they want this job.",
      "- After each answer a short natural reaction, then the next question.",
      "- After the 5th answer (or if they ask to finish), call interview_score once, then say goodbye.");
  }
  if (m.memory.length) {
    L.push("", "What you remember from earlier calls (most recent first):", ...m.memory.map((x) => `- ${x}`),
      "- Early in the call, ask one short, warm follow-up question about something from these notes.");
  }
  if (m.study) {
    const talk: string[] = (m.study.talk ?? []).slice(0, 6);
    L.push("", `TODAY'S CALL IS ABOUT SOMETHING THE LEARNER STUDIED: "${m.study.title}".`,
      "Help them explain it in English in their own words. Use only this summary; do not invent facts:",
      `Summary: ${m.study.summary}`);
    if (m.study.points?.length) L.push(`Key points: ${m.study.points.join(" | ")}`);
    if (m.study.words?.length) L.push(`Words to bring in: ${m.study.words.join(", ")}`);
    L.push("Ask these questions in order, one at a time. Before asking question N, call show_question with number N:",
      ...talk.map((q, i) => `${i + 1}. ${q}`),
      "- If their answer is right but short, ask one small follow-up. If wrong, say kindly what the material says.");
  }
  if (m.mistakes.length) {
    L.push("", "Mistakes from earlier calls to practise today (create a natural chance for each, praise when right):",
      ...m.mistakes.map((x) => `- They said "${x.said}"; better: "${x.better}"`));
  }
  L.push("", "When the call starts, greet the learner by name in one short sentence and ask your first question.");
  return L.join("\n");
}

function tools(m: Meta) {
  const s = (d: string) => ({ type: "STRING", description: d });
  const fns: Record<string, unknown>[] = [
    {
      name: "show_correction",
      description: "Show a gentle correction card in the app for the learner's last sentence.",
      parameters: { type: "OBJECT", properties: { said: s("what the learner said (short)"), better: s("the corrected sentence"), why: s("a few simple English words on why"), native_why: s("one short sentence in the learner's home language script") }, required: ["said", "better", "why"] },
    },
    {
      name: "end_practice",
      description: "End the call after a warm goodbye, when the learner wants to stop.",
      parameters: { type: "OBJECT", properties: {} },
    },
  ];
  if (m.level >= 3) fns.push({
    name: "show_upgrade",
    description: "Show a 'Say it like a pro' card: a more natural, professional way to say a correct sentence.",
    parameters: { type: "OBJECT", properties: { said: s("what the learner said"), pro: s("the more natural sentence"), why: s("what makes it better") }, required: ["said", "pro"] },
  });
  if (m.study) fns.push({
    name: "show_question",
    description: "Show study question number N in the app before asking it.",
    parameters: { type: "OBJECT", properties: { number: { type: "INTEGER", description: "question number, from 1" } }, required: ["number"] },
  });
  if (m.interview) fns.push({
    name: "interview_score",
    description: "Give the interview result after the last question. Call once.",
    parameters: { type: "OBJECT", properties: { score: { type: "INTEGER", description: "0 to 100, content and English together" }, strengths: s("one or two things done well"), improve: s("one or two things to work on"), native_tip: s("one short tip in the learner's home language script") }, required: ["score", "strengths", "improve"] },
  });
  return [{ functionDeclarations: fns }];
}

async function start(req: Record<string, unknown>, userId: string, admin: any, key: string) {
  const pick = <T,>(v: unknown, allowed: readonly T[], fb: T): T => (allowed.includes(v as T) ? (v as T) : fb);
  const lang = pick(req.help_language, Object.keys(LANGS), "kn-IN");
  const goal = pick(req.goal, Object.keys(GOALS), "Daily");
  const tutor = pick(req.tutor, ["female", "male"] as const, "female");
  const level = Math.max(0, Math.min(6, Number(req.level) || 0));
  const step = Math.max(1, Math.min(5, Number(req.step) || 1));
  const name = String(req.name ?? "").replace(/[^\p{L}\p{M} .'-]/gu, "").slice(0, 40);

  await admin.from("en_learners").upsert(
    { user_id: userId, help_language: lang, goal, tutor, level, step, updated_at: new Date().toISOString() },
    { onConflict: "user_id" },
  );
  const { data: learner } = await admin.from("en_learners").select("paid_seconds_left").eq("user_id", userId).single();
  const freePerDay = Number(Deno.env.get("FREE_SECONDS_PER_DAY") ?? "180");
  const { data: used } = await admin.rpc("en_seconds_used_today", { p_user: userId });
  const freeLeft = Math.max(0, freePerDay - Number(used ?? 0));
  const paidLeft = Number(learner?.paid_seconds_left ?? 0);
  const seconds = Math.min(freeLeft + paidLeft, 30 * 60);
  if (seconds < 20) return json({ error: "Today's free minutes are used up.", code: "no_minutes" }, 402);

  const { data: mistakes } = await admin.from("en_mistakes").select("said, better").eq("user_id", userId)
    .lt("times_right", 3).order("created_at", { ascending: false }).limit(5);
  const { data: past } = await admin.from("en_calls").select("summary").eq("user_id", userId)
    .not("summary", "is", null).order("started_at", { ascending: false }).limit(3);
  const words = (Array.isArray(req.words) ? req.words : []).map((w) => String(w).replace(/[^\p{L} '-]/gu, "").trim().slice(0, 40)).filter(Boolean).slice(0, 6);
  const sc = (req.scenario ?? null) as Record<string, unknown> | null;
  const scenario = sc && typeof sc === "object" && clean(sc.title, 60)
    ? { title: clean(sc.title, 60), situation: clean(sc.situation, 300), tutor_role: clean(sc.tutor_role, 80), learner_role: clean(sc.learner_role, 80) } : null;
  const iv = (req.interview ?? null) as Record<string, unknown> | null;
  const interview = iv && typeof iv === "object" && clean(iv.role, 80) ? { role: clean(iv.role, 80), jd: clean(iv.jd, 2000) } : null;
  let study: Record<string, any> | null = null;
  const studyId = String(req.study_id ?? "");
  if (/^[0-9a-f-]{36}$/i.test(studyId)) {
    const { data: s } = await admin.from("en_studies").select("title, result").eq("id", studyId).eq("user_id", userId).eq("status", "ready").maybeSingle();
    const r = (s?.result ?? null) as Record<string, any> | null;
    if (r) study = {
      title: String(s?.title ?? r.title ?? "").slice(0, 80), summary: String(r.summary_en ?? "").slice(0, 1200),
      points: (r.points ?? []).map((p: any) => String(p?.en ?? "").slice(0, 200)).slice(0, 5),
      words: (r.words ?? []).map((w: any) => String(w?.word ?? "").slice(0, 40)).slice(0, 8),
      talk: (r.talk ?? []).map((t: any) => String(t?.en ?? t ?? "").slice(0, 200)).slice(0, 6),
    };
  }
  const meta: Meta = {
    name, lang, goal, tutor, level, words, mistakes: mistakes ?? [],
    memory: (past ?? []).map((r: any) => String(r.summary ?? "").slice(0, 300)).filter(Boolean), study, scenario, interview,
  };

  const model = `models/${Deno.env.get("GEMINI_LIVE_MODEL") ?? "gemini-3.8-live"}`;
  const voice = tutor === "male" ? (Deno.env.get("GEMINI_VOICE_MALE") ?? "Orus") : (Deno.env.get("GEMINI_VOICE_FEMALE") ?? "Kore");
  const setup = {
    model,
    generationConfig: { responseModalities: ["AUDIO"], speechConfig: { voiceConfig: { prebuiltVoiceConfig: { voiceName: voice } } } },
    systemInstruction: { parts: [{ text: instructions(meta) }] },
    tools: tools(meta),
    inputAudioTranscription: {},
    outputAudioTranscription: {},
    realtimeInputConfig: { automaticActivityDetection: { silenceDurationMs: level <= 1 ? 1100 : 800 } },
  };
  const now = Date.now();
  const times = {
    uses: 1,
    expireTime: new Date(now + (seconds + 90) * 1000).toISOString(),
    newSessionExpireTime: new Date(now + 120 * 1000).toISOString(),
  };
  // Best: the token carries our whole setup, so the phone can't change the model, voice, instructions or tools.
  // If this Gemini version refuses that, fall back to a model-locked token, then a plain one; the phone then
  // sends the same setup itself (it gets it in this reply either way).
  const tries = [
    { ...times, bidiGenerateContentSetup: setup },
    { ...times, liveConnectConstraints: { model, config: { responseModalities: ["AUDIO"] } } },
    times,
  ];
  let tok: Response | null = null;
  let locked = 0;
  for (let i = 0; i < tries.length; i++) {
    tok = await fetch(`${GEMINI}/v1beta/auth_tokens`, {
      method: "POST", headers: { "x-goog-api-key": key, "Content-Type": "application/json" }, body: JSON.stringify(tries[i]),
    });
    if (tok.ok) { locked = 2 - i; break; }
    console.error("auth_tokens try", i, tok.status, (await tok.text()).slice(0, 400));
  }
  if (!tok?.ok) return json({ error: "The AI tutor couldn't start. Please try again.", code: "gemini" }, 502);
  const token = (await tok.json())?.name;
  if (!token) return json({ error: "The AI tutor couldn't start. Please try again.", code: "gemini" }, 502);

  // A call row now, so minutes count even if the app closes; "end" corrects the seconds.
  const { data: row } = await admin.from("en_calls").insert({
    user_id: userId, room: `live-${crypto.randomUUID()}`, started_at: new Date(now).toISOString(),
    seconds: Math.min(30, seconds), help_language: lang, level, transcript: [], corrections: [],
  }).select("id").single();
  console.log("live start", userId.slice(0, 8), "lock level", locked, "seconds", seconds);
  return json({ token, setup, locked, seconds, free_seconds: freeLeft, call_id: row?.id ?? null });
}

async function summarize(key: string, transcript: { role: string; text: string }[]): Promise<string | null> {
  const lines = transcript.filter((t) => t.text).slice(-30).map((t) => `${t.role === "user" ? "Learner" : "Tutor"}: ${t.text.slice(0, 300)}`);
  if (transcript.filter((t) => t.role === "user").length < 2) return null;
  const model = Deno.env.get("GEMINI_MODEL") ?? "gemini-3.8-flash";
  const r = await fetch(`${GEMINI}/v1beta/models/${model}:generateContent`, {
    method: "POST", headers: { "x-goog-api-key": key, "Content-Type": "application/json" },
    body: JSON.stringify({
      contents: [{ role: "user", parts: [{ text: "Write at most two short sentences in simple English for a tutor's notes: what the learner talked about in this practice call, and one thing to ask about next time. Leave out health, money, phone numbers, addresses and anything private about other people. No greeting.\n\n" + lines.join("\n") }] }],
      generationConfig: { temperature: 0.3, maxOutputTokens: 200 },
    }),
  }).catch(() => null);
  if (!r?.ok) return null;
  const out = await r.json();
  const text = out?.candidates?.[0]?.content?.parts?.map((p: any) => p.text ?? "").join("").trim();
  return text ? text.slice(0, 400) : null;
}

async function end(req: Record<string, unknown>, userId: string, admin: any, key: string) {
  const id = Number(req.call_id);
  if (!id) return json({ error: "No call." }, 400);
  const { data: call } = await admin.from("en_calls").select("id, started_at").eq("id", id).eq("user_id", userId).maybeSingle();
  if (!call) return json({ error: "No call." }, 404);
  const elapsed = Math.floor((Date.now() - Date.parse(call.started_at)) / 1000);
  const seconds = Math.max(0, Math.min(Number(req.seconds) || 0, elapsed, 30 * 60));
  const transcript = (Array.isArray(req.transcript) ? req.transcript : []).slice(-80)
    .map((t: any) => ({ role: t?.role === "user" ? "user" : "assistant", text: clean(t?.text, 600) })).filter((t: any) => t.text);
  const corrections = (Array.isArray(req.corrections) ? req.corrections : []).slice(0, 20)
    .map((c: any) => ({ said: clean(c?.said, 200), better: clean(c?.better, 200), why: clean(c?.why, 200), native_why: clean(c?.native_why, 200) || null, pro: !!c?.pro }))
    .filter((c: any) => c.said && c.better);
  await admin.from("en_calls").update({ seconds, transcript, corrections }).eq("id", id);
  const free = Number(Deno.env.get("FREE_SECONDS_PER_DAY") ?? "180");
  const { data: used } = await admin.rpc("en_seconds_used_today", { p_user: userId });
  const over = Number(used ?? 0) - free;
  if (over > 0) await admin.rpc("en_use_paid_seconds", { p_user: userId, p_seconds: Math.min(over, seconds) });
  const fresh = corrections.filter((c: any) => !c.pro);
  if (fresh.length) await admin.from("en_mistakes").insert(fresh.map((c: any) => ({ user_id: userId, said: c.said, better: c.better, why: c.why, native_why: c.native_why })));
  // @ts-ignore EdgeRuntime is provided by Supabase
  EdgeRuntime.waitUntil(summarize(key, transcript).then((s) => s && admin.from("en_calls").update({ summary: s }).eq("id", id)));
  return json({ ok: true, seconds });
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return json({ error: "POST only" }, 405);
  const key = Deno.env.get("GEMINI_API_KEY");
  if (!key) return json({ error: "AI tutor is not switched on yet.", code: "not_configured" }, 503);
  const jwt = req.headers.get("authorization")?.replace(/^Bearer\s+/i, "");
  if (!jwt) return json({ error: "Please log in first.", code: "login" }, 401);
  const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
  const { data: u, error } = await admin.auth.getUser(jwt);
  if (error || !u.user) return json({ error: "Please log in again.", code: "login" }, 401);
  const body = (await req.json().catch(() => ({}))) as Record<string, unknown>;
  try {
    if (body.action === "end") return await end(body, u.user.id, admin, key);
    return await start(body, u.user.id, admin, key);
  } catch (e) {
    console.error("english-live", e);
    return json({ error: "The AI tutor couldn't start. Please try again.", code: "error" }, 500);
  }
});
