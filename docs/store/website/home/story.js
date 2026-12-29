// What happens to Mo. Monday is ticked. Then nothing gets done and he goes grey, until on Saturday one task
// brings him back, and there time stops. It plays by itself, once; for somebody who scrolled away before the
// end, it begins again when they come back. Whoever presses an arrow or ticks a day has the clock from then
// on: time stands still until they move it.

// The parts of his film (mo.mp4) in seconds, from and to, as website_film.py cut it.
const FILM = {
  content: [0.0167, 5.7167],
  judging: [5.9833, 9.5833],
  sulking: [9.85, 14.4833],
  waiting: [14.75, 17.95],
  revive: [18.2167, 22.1833],
  company: [22.45, 27.1833],
  leap: 18.7167,
};

// How he is after so many empty days: his part of the film, how warm he is, and how tall in it.
const MOODS = [
  { part: "content", warm: 1, tall: 343 },
  { part: "judging", warm: 0.72, tall: 291.5 },
  { part: "sulking", warm: 0.38, tall: 205.8 },
  { part: "waiting", warm: 0, tall: 171.5 },
];
const BLAZES = MOODS[0].tall;
// How warm he is while he comes back, in seconds from the tick.
const BURST = [[0.1, 0], [0.4, 1.5], [1.65, 1.1], [2.85, 1]];

// Of a day this much is light. The sun stands highest at NOON, and where time stands still it is at REST.
const LIGHT = 0.74;
const NOON = LIGHT / 2;
const REST = 0.5;

// The story goes from one ticked day to the next, so many days later, and this is when they get ticked.
const DAYS = 5;
const TICK = 0.34;
// Days in a second: while the story plays, when somebody steps through them, and the most there may ever
// be, however fast somebody scrolls: the sky must not flash.
const STORY = 1 / 3.2;
const STEP = 0.75;
const FASTEST = 1.1;
// From the tick until the spark reaches him.
const FLIGHT = 0.38;

export function tellStory({ video, stage, spark, day, keep }) {
  const names = day.dataset.names.split(" ");
  const [leaf, box, back, next] = ["b", ".box", ".before", ".after"].map((name) => day.querySelector(name));
  const kept = new Set();
  // Those that were ticked only because somebody went by them on the page.
  const passed = new Set();
  // Days since the first Monday, how far they are to go, and whether they still go there by themselves.
  let time = 0, aim = DAYS + REST, alone = true, first = 0;
  let along = null, today = 0, part = "content", tall = BLAZES, litAt = -1e9;

  leaf.textContent = names[0];
  back.disabled = true;

  // A phone that saves power may refuse. Then he stands still, and a tap is one that may play.
  const play = () => video.play().catch(() => {});
  function jump(to) {
    video.currentTime = to;
    play();
  }

  /** From what he is doing into another part of the film, the one drawn into the other. */
  function change(to, body, at = FILM[to][0]) {
    keep(tall, body);
    [part, tall] = [to, body];
    jump(at);
  }

  /** He bursts into flame. He is still grey when that begins, or he burns already and only leaps. */
  function flare(grey) {
    if (grey) change("revive", MOODS.at(-1).tall);
    else change("revive", BLAZES, FILM.leap);
    tall = BLAZES;
  }

  /** How he gets up on a day: with every empty day before it he has less of his fire. */
  function mood(count) {
    let empty = 0;
    while (empty < count && empty < MOODS.length - 1 && !kept.has(count - 1 - empty)) empty++;
    return kept.has(count) ? MOODS[0] : MOODS[empty];
  }

  function turnTo(count) {
    const way = Math.sign(count - today);
    today = count;
    back.disabled = count === 0;
    const turn = leaf.animate([{ transform: "none" }, { transform: `rotateX(${way * -90}deg)` }], { duration: 130, easing: "ease-in" });
    turn.onfinish = () => {
      leaf.textContent = names[count % 7];
      show();
      leaf.animate([{ transform: `rotateX(${way * 90}deg)` }, { transform: "none" }], { duration: 170, easing: "ease-out" });
    };
  }

  function show() {
    day.classList.toggle("kept", kept.has(today));
    box.setAttribute("aria-pressed", kept.has(today));
  }

  /** The day is done: a spark flies up to him and he bursts into flame, from the grey or from where he stands. */
  function tick() {
    if (kept.has(today)) return;
    const grey = part === "waiting";
    kept.add(today);
    show();
    const from = box.getBoundingClientRect(), to = stage.getBoundingClientRect();
    const x = to.left + to.width / 2 - from.left - from.width / 2, y = to.bottom - to.height * 0.36 - from.top - from.height / 2;
    spark.style.left = `${from.left + from.width / 2}px`;
    spark.style.top = `${from.top + from.height / 2}px`;
    spark.animate(
      [
        { opacity: 1, transform: "scale(0.6)" },
        { opacity: 1, transform: `translate(${x * 0.35 - 30}px, ${y * 0.6}px) scale(1.5)`, offset: 0.6 },
        { opacity: 0.6, transform: `translate(${x}px, ${y}px) scale(2.4)` },
      ],
      { duration: FLIGHT * 1000, easing: "ease-in" },
    );
    // Only a frozen world has something to melt.
    if (grey) litAt = performance.now() + FLIGHT * 1000;
    flare(grey);
  }

  /** Somebody takes the clock and moves it by so many days. */
  function go(days) {
    aim = Math.max(0, Math.floor(alone ? time : aim) + days) + REST;
    alone = false;
  }

  back.addEventListener("click", () => go(-1));
  next.addEventListener("click", () => go(1));
  box.addEventListener("click", () => {
    tick();
    alone = false;
    // The day is far from over, whenever that was.
    aim = today + Math.min(Math.max(time % 1, REST), LIGHT - 0.1);
  });
  // Nobody is drawn in a hidden tab, so his film waits as well.
  document.addEventListener("visibilitychange", () => (document.hidden ? video.pause() : play()));
  for (const touch of ["touchend", "click"]) addEventListener(touch, () => video.paused && play());
  play();

  return {
    /** How warm he is. */
    warmth: () => (part === "revive" ? between(BURST, video.currentTime - FILM.revive[0]) : (MOODS.find((mood) => mood.part === part) ?? MOODS[0]).warm),
    /** Seconds since his heat went out, or -1. */
    since: (now) => (now >= litAt && now - litAt < 4000 ? (now - litAt) / 1000 : -1),

    /** [away] is how many pictures down the page somebody is, or null while they are with him on his hill. */
    step(seconds, away) {
      if (away !== null && along === null) {
        tick();
        alone &&= today < first + DAYS;
        along = Math.floor(time) + 1 + NOON;
      } else if (away === null && along !== null) {
        along = null;
        first = today;
        aim = today + (alone ? DAYS : 0) + REST;
        // What came after this day has yet to come.
        for (const later of passed) if (later > today) kept.delete(later);
        passed.clear();
        flare();
      }

      const left = (along === null ? aim : along + away - 1) - time;
      // Where the browser will not play him yet, the days wait for him.
      const most = video.paused ? 0 : seconds * (along !== null ? FASTEST : alone ? STORY : STEP);
      time += Math.max(-most, Math.min(most, left * Math.min(1, seconds * (along === null ? 3 : 9))));

      if (Math.floor(time) !== today) turnTo(Math.floor(time));
      // With him along every day is a good one.
      if (along !== null && !kept.has(today)) {
        kept.add(today);
        passed.add(today);
      }
      if (alone && (today === first || today === first + DAYS) && time % 1 > TICK) tick();
      day.classList.toggle("missed", !kept.has(today) && time % 1 > LIGHT);

      if (!video.seeking) {
        const at = video.currentTime, [from, to] = FILM[part];
        // It is still dark when he has made up his mind about the day before.
        const wants = along === null ? mood(Math.floor(time + 0.08)) : { part: "company", tall: BLAZES };
        if (part === "revive" ? at >= to || wants.tall !== BLAZES : wants.part !== part) change(wants.part, wants.tall);
        else if (at >= to) jump(from + (at - to));
      }
      return light(time);
    },
  };
}

/** Where the sun is on its way across, from 0 to 1, and how high, below 0 at night. */
function light(days) {
  const part = ((days % 1) + 1) % 1;
  const night = (part - LIGHT) / (1 - LIGHT);
  return part < LIGHT ? { across: part / LIGHT, height: Math.sin((Math.PI * part) / LIGHT) } : { across: night < 0.5 ? 1 : 0, height: -Math.sin(Math.PI * night) };
}

/** The value at one place of a list of [place, value]. */
export function between(keys, at) {
  const next = keys.findIndex(([when]) => when > at);
  if (next < 1) return keys[next < 0 ? keys.length - 1 : 0][1];
  const [from, a] = keys[next - 1], [to, b] = keys[next];
  return a + ((b - a) * (at - from)) / (to - from);
}
