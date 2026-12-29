// What happens to Mo. Four days pass and nothing gets done, and he goes grey; the next is ticked, and he
// burns again. All of it plays by itself; a tap on the day only ticks it sooner.
// His acting is a film (mo.mp4). The parts of it in seconds, as website_film.py cut it:
const FILM = { wait: 7.6833, waitEnds: 10.8833, revive: 11.15, leap: 11.65, company: 15.1167, companyEnds: 19.85 };

// When each day begins, and when the last of them is ticked: just as he looks at it.
const DAYS = [0, 2.1, 4, 5.8, 7.6, 10];
const FIRST_TICK = 0.5;
const TICK = 12.55;
// From the tick until the spark reaches him.
const FLIGHT = 0.38;
// How warm he is through the film: [second, warmth].
const WARMTH = [[0, 1], [2.4, 1], [4.2, 0.72], [5.4, 0.62], [6.2, 0.38], [7.2, 0.3], [7.9, 0], [11.25, 0], [11.55, 1.5], [12.8, 1.1], [14, 1]];

// Of a day this much is light. The sun stands highest at NOON.
const LIGHT = 0.74;
const NOON = LIGHT / 2;
// The most days that may pass in a second, however fast somebody scrolls: the sky must not flash.
const FASTEST = 1.1;

export function tellStory({ video, day, stage, spark }) {
  const names = day.dataset.names.split(" ");
  const leaf = day.querySelector("b");
  leaf.textContent = names[0];
  let number = 0, begun = 0, loops = 0, ticked = false, litAt = -1e9;
  // Once the day is ticked, or he is brought along, the rest of the day passes with the rest of the film.
  let rest = null;
  let along = null;
  let shown = 0;

  // A phone that saves power may refuse. Then he stands still, and a tap is one that may play.
  const play = () => video.play().catch(() => {});
  function jump(to) {
    video.currentTime = to;
    play();
  }

  const told = () => video.currentTime + loops * (FILM.waitEnds - FILM.wait);
  const phase = () => {
    if (rest) return rest.day + (1 - rest.day % 1) * Math.min(1, Math.max(0, (video.currentTime - rest.from) / (FILM.company - rest.from)));
    const ends = DAYS[number + 1] ?? DAYS[number] + 2 * (TICK - DAYS[number]);
    return begun + number + Math.min(0.99, (told() - DAYS[number]) / (ends - DAYS[number]));
  };

  function turnTo(count, done = false) {
    ticked = done;
    const name = names[count % 7];
    const turn = leaf.animate([{ transform: "none" }, { transform: "rotateX(-90deg)" }], { duration: 130, easing: "ease-in" });
    turn.onfinish = () => {
      leaf.textContent = name;
      day.classList.toggle("kept", ticked);
      day.classList.remove("missed");
      leaf.animate([{ transform: "rotateX(90deg)" }, { transform: "none" }], { duration: 170, easing: "ease-out" });
    };
  }

  function tick() {
    if (ticked) return;
    ticked = true;
    day.classList.add("kept");
    day.classList.remove("missed");
    const from = day.querySelector("i").getBoundingClientRect(), to = stage.getBoundingClientRect();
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
  }

  /** He bursts into flame, from the grey or from where he stands, and the day goes on from there. */
  function flare() {
    if (rest) return;
    const grey = video.currentTime >= FILM.wait - 0.3 && video.currentTime < FILM.revive;
    rest = { day: phase(), from: grey ? FILM.revive : FILM.leap };
    // Only a frozen world has something to melt.
    if (grey) litAt = performance.now() + FLIGHT * 1000;
    jump(rest.from);
  }

  function begin() {
    begun = Math.round(phase());
    number = loops = 0;
    rest = null;
    turnTo(begun);
    jump(0);
  }

  day.addEventListener("click", () => {
    if (ticked || rest) return;
    tick();
    flare();
  });
  // Nobody is drawn in a hidden tab, so his film waits as well.
  document.addEventListener("visibilitychange", () => (document.hidden ? video.pause() : play()));
  for (const touch of ["touchend", "click"]) addEventListener(touch, () => video.paused && play());
  play();

  return {
    /** How warm he is. */
    warmth: () => between(WARMTH, video.currentTime),
    /** Seconds since his heat went out, or -1. */
    since: (now) => (now >= litAt && now - litAt < 4000 ? (now - litAt) / 1000 : -1),

    /** [away] is how many pictures down the page somebody is, or null while they are with him on his hill. */
    step(seconds, away) {
      if (away !== null && !along) {
        if (!ticked) tick();
        flare();
        along = { noon: Math.floor(phase()) + 1 + NOON };
      } else if (away === null && along) {
        along = null;
        rest = null;
        begun = Math.floor(shown);
        number = 0;
        flare();
        rest.day = shown;
        turnTo(begun, true);
      }
      const at = video.currentTime;
      if (!video.seeking) {
        if (rest && at >= FILM.company && !along) begin();
        else if (along && at >= FILM.companyEnds) jump(FILM.company + (at - FILM.companyEnds));
        else if (!rest) neglect(at);
      }
      const aim = along ? along.noon + away - 1 : phase();
      const most = FASTEST * seconds;
      shown += Math.max(-most, Math.min(most, (aim - shown) * Math.min(1, seconds * 9)));
      return light(shown);
    },
  };

  function neglect(at) {
    if (at >= FILM.waitEnds) {
      loops += 1;
      jump(FILM.wait + (at - FILM.waitEnds));
      return;
    }
    const now = told();
    if (number + 1 < DAYS.length && now >= DAYS[number + 1]) {
      number += 1;
      turnTo(begun + number);
    } else if (number === 0 && now >= FIRST_TICK) tick();
    else if (number === DAYS.length - 1 && now >= TICK) {
      tick();
      flare();
    } else if (!ticked && phase() % 1 > LIGHT) day.classList.add("missed");
  }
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
