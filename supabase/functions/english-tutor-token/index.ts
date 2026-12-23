// English app: start an AI tutor call.
// Checks the logged-in learner's minutes for today, saves their choices, and returns a LiveKit token
// for a new room with the "english-tutor" agent dispatched into it.
//
// Secrets (Supabase > Edge Functions > Secrets, pasted by the owner): LIVEKIT_URL, LIVEKIT_API_KEY,
// LIVEKIT_API_SECRET. Optional: ENGLISH_TUTOR_AGENT (default "english-tutor"), FREE_SECONDS_PER_DAY (default 180).
// Deploy with verify_jwt on: only logged-in users can call it.
import { createClient } from "npm:@supabase/supabase-js@2";
import { AccessToken, RoomAgentDispatch, RoomConfiguration } from "npm:livekit-server-sdk@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

const LANGS = ["kn-IN", "hi-IN", "te-IN", "ta-IN", "ml-IN", "mr-IN", "bn-IN", "gu-IN", "pa-IN", "od-IN"];
const GOALS = ["Interview", "Office", "Daily", "Study", "Business", "Confidence"];

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { ...cors, "Content-Type": "application/json" } });
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return json({ error: "POST only" }, 405);

  const LIVEKIT_URL = Deno.env.get("LIVEKIT_URL");
  const LIVEKIT_API_KEY = Deno.env.get("LIVEKIT_API_KEY");
  const LIVEKIT_API_SECRET = Deno.env.get("LIVEKIT_API_SECRET");
  if (!LIVEKIT_URL || !LIVEKIT_API_KEY || !LIVEKIT_API_SECRET) {
    return json({ error: "AI tutor is not switched on yet.", code: "not_configured" }, 503);
  }

  const jwt = req.headers.get("authorization")?.replace(/^Bearer\s+/i, "");
  if (!jwt) return json({ error: "Please log in first.", code: "login" }, 401);

  const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
  const { data: userData, error: userError } = await admin.auth.getUser(jwt);
  if (userError || !userData.user) return json({ error: "Please log in again.", code: "login" }, 401);
  const userId = userData.user.id;

  const body = (await req.json().catch(() => ({}))) as Record<string, unknown>;
  const pick = <T,>(v: unknown, allowed: readonly T[], fallback: T): T => (allowed.includes(v as T) ? (v as T) : fallback);
  const helpLanguage = pick(body.help_language, LANGS, "kn-IN");
  const goal = pick(body.goal, GOALS, "Daily");
  const tutor = pick(body.tutor, ["female", "male"] as const, "female");
  const level = Math.max(0, Math.min(6, Number(body.level) || 0));
  const step = Math.max(1, Math.min(5, Number(body.step) || 1));
  const name = String(body.name ?? "").replace(/[^\p{L}\p{M} .'-]/gu, "").slice(0, 40);

  // Save the learner's choices; plan and paid minutes are never taken from the app.
  await admin.from("en_learners").upsert(
    { user_id: userId, help_language: helpLanguage, goal, tutor, level, step, updated_at: new Date().toISOString() },
    { onConflict: "user_id" },
  );
  const { data: learner } = await admin.from("en_learners").select("plan, paid_seconds_left").eq("user_id", userId).single();

  const freePerDay = Number(Deno.env.get("FREE_SECONDS_PER_DAY") ?? "180");
  const { data: used } = await admin.rpc("en_seconds_used_today", { p_user: userId });
  const freeLeft = Math.max(0, freePerDay - Number(used ?? 0));
  const paidLeft = Number(learner?.paid_seconds_left ?? 0);
  const seconds = freeLeft + paidLeft;
  if (seconds < 20) {
    return json({ error: "Today's free minutes are used up.", code: "no_minutes", free_seconds: 0, paid_seconds: paidLeft }, 402);
  }

  const { data: mistakes } = await admin.from("en_mistakes")
    .select("said, better").eq("user_id", userId).lt("times_right", 3)
    .order("created_at", { ascending: false }).limit(5);

  // Today's new words from the app, for the tutor to bring into the talk (letters only, at most 6).
  const words = (Array.isArray(body.words) ? body.words : [])
    .map((w) => String(w).replace(/[^\p{L} '-]/gu, "").trim().slice(0, 40)).filter(Boolean).slice(0, 6);

  // Roleplay scene or interview practice chosen in the app (plain text, short).
  const clean = (v: unknown, n: number) => String(v ?? "").replace(/[\u0000-\u001f<>]/g, " ").trim().slice(0, n);
  const sc = (body.scenario ?? null) as Record<string, unknown> | null;
  const scenario = sc && typeof sc === "object" && clean(sc.title, 60)
    ? { title: clean(sc.title, 60), situation: clean(sc.situation, 300), tutor_role: clean(sc.tutor_role, 80), learner_role: clean(sc.learner_role, 80) }
    : null;
  const iv = (body.interview ?? null) as Record<string, unknown> | null;
  const interview = iv && typeof iv === "object" && clean(iv.role, 80) ? { role: clean(iv.role, 80), jd: clean(iv.jd, 2000) } : null;

  // Tutor memory: the notes from the learner's last 3 calls.
  const { data: past } = await admin.from("en_calls").select("summary").eq("user_id", userId)
    .not("summary", "is", null).order("started_at", { ascending: false }).limit(3);
  const memory = (past ?? []).map((r: { summary: string | null }) => String(r.summary ?? "").slice(0, 300)).filter(Boolean);

  // "Learn from anything": a call about something the learner read (only their own, ready studies).
  let study: Record<string, unknown> | null = null;
  const studyId = String(body.study_id ?? "");
  if (/^[0-9a-f-]{36}$/i.test(studyId)) {
    const { data: s } = await admin.from("en_studies").select("title, result")
      .eq("id", studyId).eq("user_id", userId).eq("status", "ready").maybeSingle();
    const r = (s?.result ?? null) as Record<string, any> | null;
    if (r) {
      study = {
        title: String(s?.title ?? r.title ?? "").slice(0, 80),
        summary: String(r.summary_en ?? "").slice(0, 1200),
        points: (Array.isArray(r.points) ? r.points : []).map((p: any) => String(p?.en ?? "").slice(0, 200)).slice(0, 5),
        words: (Array.isArray(r.words) ? r.words : []).map((w: any) => String(w?.word ?? "").slice(0, 40)).slice(0, 8),
        talk: (Array.isArray(r.talk) ? r.talk : []).map((t: any) => String(t?.en ?? t ?? "").slice(0, 200)).slice(0, 6),
      };
    }
  }

  const agentName = Deno.env.get("ENGLISH_TUTOR_AGENT") ?? "english-tutor";
  const roomName = `en-${userId.slice(0, 8)}-${Date.now()}`;
  const metadata = JSON.stringify({
    user_id: userId, name, help_language: helpLanguage, goal, tutor, level, step,
    seconds: Math.min(seconds, 30 * 60), free_seconds: freeLeft, mistakes: mistakes ?? [], study, words, scenario, interview, memory,
  });
  const token = new AccessToken(LIVEKIT_API_KEY, LIVEKIT_API_SECRET, { identity: `learner-${userId}`, name, ttl: "40m" });
  token.addGrant({ room: roomName, roomJoin: true, canPublish: true, canSubscribe: true, canPublishData: true });
  token.roomConfig = new RoomConfiguration({ agents: [new RoomAgentDispatch({ agentName, metadata })] });

  return json({ url: LIVEKIT_URL, token: await token.toJwt(), room: roomName, seconds: Math.min(seconds, 30 * 60), free_seconds: freeLeft });
});
