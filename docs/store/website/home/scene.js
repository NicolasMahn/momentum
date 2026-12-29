// Mo on his hill. The sun comes and goes, and at night he is the only light there is: left alone he goes
// grey and the world freezes over. Whoever scrolls takes him along, into the corner of the page.
// What happens to him is in story.js; the world is drawn here.
import { between, tellStory } from "./story.js";

// The film's picture in his own units, and where his feet are in it.
const PICTURE = { width: 480, height: 562, feet: [240, 536], tall: 400 };

// How many times his own height the strip in front of the page is, as page.css has it.
const CORNER = 1.6;

const VERTEX = "attribute vec2 at; void main() { gl_Position = vec4(at, 0.0, 1.0); }";

const FRAGMENT = `
precision highp float;
uniform vec2 size, feet, look, sun;
// [body] is his size in the world's units, [up] the height of the sun: 1 at noon, below 0 at night.
uniform float unit, body, time, warm, chill, since, wind, dpr, up;
// While he wakes: how far from him it is light already, and how much of him is there, across and up.
uniform float dawn;
uniform vec2 grown;
// His picture now, and the last one of the mood before. [turn] is how large each is drawn, and up to where the new one has come.
uniform sampler2D film, last;
uniform vec3 turn;
uniform vec3 night, ember, flame, glow, ice, snowlight;

// Chance, for whole numbers only and in whole numbers small enough to be exact. Graphics chips round
// fractions differently, and on a Pixel that tore the hills into cliffs.
float wrap(float x) { return x - 289.0 * floor((x + 0.5) / 289.0); }
float mixed(float x) { return wrap((34.0 * x + 1.0) * x); }
float hash(vec2 p) { return mixed(wrap(mixed(wrap(p.x)) + wrap(p.y))) / 289.0; }
float noise(vec2 p) {
  vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}
float square(float x) { return x * x; }
// From 1 at [from] down to 0 at [to]. smoothstep promises nothing when its edges are the wrong way round.
float falls(float from, float to, float x) { return 1.0 - smoothstep(from, to, x); }
float ridge(float x) { return noise(vec2(x, 0.0)) * 0.6 + noise(vec2(x * 2.3, 7.0)) * 0.28 + noise(vec2(x * 6.1, 3.0)) * 0.12; }

// Flakes of one depth: they fall, sway and are blown about by whoever moves over the page.
float flakes(vec2 p, float cell, float speed, float seed) {
  p.x += wind * speed * 0.6 + sin(time * 0.6 + p.y / cell * 0.7 + seed) * cell * 0.25;
  p.y -= time * speed;
  vec2 i = floor(p / cell), f = fract(p / cell);
  float h = hash(i + seed);
  vec2 at = vec2(0.25 + 0.5 * h, 0.25 + 0.5 * hash(i + seed + 9.0));
  float r = (0.035 + 0.05 * hash(i + seed + 4.0));
  return falls(r * 0.35, r, length(f - at)) * step(0.45, h);
}

// Mo in one of his pictures, at a place seen from his feet: his colours, already multiplied by how solid he is, and
// that. The picture has the colours above and how solid he is below.
vec4 seen(sampler2D picture, vec2 at) {
  vec2 whole = vec2(${PICTURE.width}.0, ${PICTURE.height}.0);
  vec2 m = (at + vec2(${PICTURE.feet[0]}.0, ${PICTURE.feet[1]}.0)) / whole;
  if (m.x <= 0.0 || m.x >= 1.0 || m.y <= 0.004 || m.y >= 0.996) return vec4(0.0);
  // Four looks to a pixel: the film is larger than he is on most screens.
  vec4 sum = vec4(0.0);
  vec2 dot_ = 0.25 / (unit * body * grown * whole);
  for (int k = 0; k < 4; k++) {
    vec2 n = clamp(m + dot_ * vec2(mod(float(k), 2.0) * 2.0 - 1.0, k < 2 ? -1.0 : 1.0), 0.004, 0.996);
    float a = texture2D(picture, vec2(n.x, 0.5 + n.y * 0.5)).r;
    sum += vec4(texture2D(picture, vec2(n.x, n.y * 0.5)).rgb * step(0.03, a), smoothstep(0.03, 0.97, a)) * 0.25;
  }
  // What flies off him is gone before it reaches the edge of his picture.
  return sum * smoothstep(0.0, 0.10, m.x) * falls(0.90, 1.0, m.x) * smoothstep(0.0, 0.10, m.y);
}

void main() {
  vec2 p = vec2(gl_FragCoord.x, size.y - gl_FragCoord.y);
  // From his feet in the world's units, so it keeps its proportions on every screen, and in his own.
  vec2 q = (p - feet) / unit;
  vec2 b = q / body;
  vec2 heart = vec2(0.0, -150.0);
  float away = length((b - heart) * vec2(1.0, 1.1));

  // The heat goes out from him as a ring when the day is ticked, and melts what it passes.
  float front = since * 1500.0;
  float reached = since < 0.0 ? 1.0 : falls(front - 260.0, front, away);
  float heat = warm * reached;
  float cold = mix(1.0, chill, reached);
  float ring = since < 0.0 ? 0.0 : exp(-square((away - front) / 90.0)) * exp(-since * 1.6);

  float flicker = 0.93 + 0.07 * noise(vec2(time * 7.0, 1.0)) + 0.05 * noise(vec2(time * 17.0, 5.0));
  float day = smoothstep(-0.12, 0.45, up);
  float dusk = exp(-square((up - 0.06) / 0.2));
  // By day his fire shows less, and the sun stays behind the cloud while he is cold.
  float light = heat * flicker * (1.0 - 0.45 * day);
  float veil = 1.0 - 0.4 * cold;

  // Sky, stars, and a cold band of light behind the hills.
  float high = clamp(-q.y / 900.0, 0.0, 1.0);
  vec3 colour = mix(mix(night, snowlight, 0.30 * cold + 0.10), night * 0.55, smoothstep(0.0, 0.75, high));
  vec3 lit = mix(mix(night, snowlight, 0.74), mix(night, snowlight, 0.46), smoothstep(0.1, 0.6, high));
  colour = mix(colour, lit, day * (1.0 - 0.3 * cold));
  colour += (ember * 0.5 + flame * 0.3) * dusk * veil * exp(-abs(p.x - sun.x) / size.x * 1.6) * exp(-max(-q.y - 130.0, 0.0) / 190.0);
  float off = length(p - sun) / dpr;
  vec3 shine = mix(mix(flame, glow, 0.55), vec3(1.0), 0.55 * day);
  colour += shine * veil * (exp(-off / 46.0) * 0.42 + exp(-off / 170.0) * 0.12) * smoothstep(-0.3, 0.1, up);
  colour = mix(colour, shine, falls(23.0, 25.0, off) * mix(1.0, 0.75, cold));
  vec2 s = (q + look * 6.0) / 26.0;
  float star = hash(floor(s) + 3.0);
  colour += ice * falls(0.0, 0.09, length(fract(s) - 0.5)) * step(0.93, star) * (0.35 + 0.35 * sin(time * (1.0 + star * 2.0) + star * 90.0)) * high * 1.6 * (1.0 - day);
  colour += (ember * 0.62 + flame * 0.16) * light * exp(-away / 120.0);
  colour += ember * 0.10 * light * exp(-away / 420.0);

  // Three ranges, each nearer one moving further when the view does.
  for (int k = 0; k < 3; k++) {
    float d = float(k);
    float x = q.x + look.x * (10.0 + 16.0 * d);
    float top = -140.0 + d * 42.0 + look.y * (4.0 + 5.0 * d) - (ridge(x / (330.0 - d * 60.0) + 11.0 * d + 3.0) - 0.42) * (250.0 - d * 60.0);
    float in_ = smoothstep(-1.0, 1.0, q.y - top);
    float deep = max(q.y - top, 0.0);
    vec3 slope = mix(night, snowlight, 0.26 - 0.055 * d + 0.24 * day) * (1.0 - 0.35 * smoothstep(0.0, 260.0, deep));
    slope += snowlight * 0.22 * exp(-deep / 10.0) * (0.55 + 0.45 * cold);
    slope += (ember * 0.4 + flame * 0.3) * dusk * veil * exp(-deep / 16.0) * exp(-abs(p.x - sun.x) / size.x * 2.0);
    slope += (ember * 0.36 + flame * 0.30) * light * exp(-away / (150.0 + 45.0 * d)) * (0.32 + 1.25 * exp(-deep / 20.0));
    colour = mix(colour, slope, in_);
  }

  // The hill he stands on.
  float x = q.x + look.x * 2.0;
  float top = -7.0 + x * x / 5200.0 + (noise(vec2(x / 60.0, 2.0)) - 0.5) * 9.0 * smoothstep(60.0, 220.0, abs(x));
  float deep = q.y - top;
  float grain = noise(q * vec2(0.05, 0.16)) * 0.6 + noise(q * vec2(0.17, 0.5)) * 0.4;
  float floorAway = length(vec2(q.x, max(deep, 0.0) * 2.4)) / body;
  vec3 snow = mix(night, snowlight, 0.36 + 0.12 * (grain - 0.5) + 0.05 * cold + 0.26 * day);
  snow += snowlight * 0.25 * exp(-max(deep, 0.0) / 7.0);
  snow += (ember * 0.55 + flame * 0.50 + glow * 0.16 * exp(-floorAway / 90.0)) * light * exp(-floorAway / 165.0) * (0.8 + 0.5 * (grain - 0.5));
  // His shadow turns with the sun, which is behind him.
  float lean = clamp((feet.x - sun.x) / size.x * 2.4, -1.4, 1.4);
  vec2 ground = vec2(q.x, max(deep, 0.0) * 2.2) / body, way = vec2(lean * 170.0, 120.0);
  float on = clamp(dot(ground, way) / dot(way, way), 0.0, 1.0);
  snow = mix(snow, night, falls(22.0, 62.0, length(ground - way * on)) * (1.0 - 0.6 * on) * day * veil * 0.5);
  float glint = step(0.985, hash(floor(p / (2.0 * dpr)))) * (0.5 + 0.5 * sin(time * 2.0 + p.x));
  snow += mix(ice, glow, clamp(light, 0.0, 1.0)) * glint * 0.28 * exp(-floorAway / 260.0);
  // It sinks into the page's own ground, where the words are.
  snow = mix(snow, night, smoothstep(20.0, 210.0, deep) * 0.86);
  colour = mix(colour, snow, smoothstep(-1.0, 1.0, deep));
  colour = mix(colour, mix(ember, flame, 0.65), ring * 0.62);

  // When he wakes, his light goes out from him and shows the world.
  float shown = falls(dawn - 260.0, dawn, away);
  colour = mix(night, colour, shown);
  colour += mix(ember, flame, 0.5) * exp(-square((away - dawn + 90.0) / 70.0)) * exp(-dawn / 900.0);

  // Mo. When he turns from one mood into the next, the new body comes up through the old one from the ground,
  // and both are drawn equally tall meanwhile.
  vec2 c = (b - heart) / grown + heart;
  vec4 him = seen(film, c / turn.x);
  if (turn.y > 0.0) him = mix(seen(last, c / turn.y), him, clamp((c.y - turn.z) / 50.0 + 0.5, 0.0, 1.0));
  colour = colour * (1.0 - him.a) + him.rgb;

  // Snow in front of him and behind; it melts where he is warm.
  vec2 f = q + look * 30.0;
  float melt = 1.0 - clamp(heat * 1.25 * exp(-away / 330.0), 0.0, 1.0);
  float falling = flakes(f, 46.0, 46.0, 1.0) * 0.55 + flakes(f * 1.0 + 17.0, 78.0, 78.0, 5.0) * 0.75 + flakes(q + look * 70.0, 150.0, 140.0, 8.0) * 0.5;
  colour += mix(ice, vec3(1.0), 0.4) * falling * melt * (0.10 + 0.80 * cold) * shown;

  // Sparks that rise from him while he burns.
  vec2 e = b + vec2(sin(time * 1.3 + b.y * 0.03) * 12.0, time * 85.0);
  vec2 cell = floor(e / 44.0);
  float spark = falls(0.0, 0.075, length(fract(e / 44.0) - 0.25 - 0.5 * vec2(hash(cell), hash(cell + 5.0)))) * step(0.80, hash(cell + 2.0));
  colour += flame * spark * light * exp(-square(b.x / 170.0)) * falls(-60.0, 20.0, b.y) * smoothstep(-620.0, -250.0, b.y) * 1.3 * shown;

  // Frost grows in from the edges of the glass.
  vec2 g = p / dpr;
  vec2 edge = min(g, size / dpr - g);
  // Less of it at the bottom, where the words are.
  float near = min(edge.x, g.y < size.y / dpr * 0.5 ? edge.y * 1.15 : edge.y * 2.6);
  float reach = 95.0 * cold * cold * cold;
  if (cold > 0.01 && near < reach + 40.0) {
    vec2 c = g / 21.0;
    float fern = abs(noise(c + noise(c * 0.6) * 3.0) - 0.5) * 2.0;
    fern = square(1.0 - fern) * (1.0 - fern) * 0.7 + noise(g / 5.0) * 0.3;
    float grown = falls(0.0, reach, near + fern * -34.0 + 26.0);
    colour = mix(colour, mix(snowlight, vec3(1.0), 0.25 + 0.5 * fern), grown * (0.18 + 0.5 * fern) * cold);
  }

  gl_FragColor = vec4(colour + (hash(floor(p) + floor(time * 60.0)) - 0.5) / 128.0, 1.0);
}`;

export async function openScene(page) {
  const find = (name) => page.querySelector(name);
  const [canvas, front, scene, video, stage] = [".world", ".front", ".scene", ".scene video", ".stage"].map(find);
  const day = find(".day");
  const pictures = [...page.querySelectorAll(".pictures figure")];
  const gl = canvas.getContext("webgl", { alpha: false, antialias: false, powerPreference: "low-power" });
  if (!gl) throw new Error("no WebGL");
  let set = prepare(gl);

  // Held whole, so a jump to another part of it never waits for the network.
  const film = await hold(video.dataset.film, (part) => page.style.setProperty("--held", part));
  video.src = URL.createObjectURL(film);
  // The dots all light up before he wakes.
  await new Promise((done) => setTimeout(done, 300));
  // A phone that saves power may not play it before it is touched. Until then the picture stands there.
  setTimeout(() => opened ?? page.classList.remove("alive"), 3000);

  const copy = front.getContext("2d", { alpha: false });
  const view = { x: 0, y: 0, toX: 0, toY: 0, wind: 0, blow: 0, near: 0, warm: 1, chill: 0 };
  let hill, under, corner, middles, night, dpr, sharpness = innerWidth < 700 ? 2 : 1.5, before = 0, pace = 16, opened;

  // From one mood into the next: how tall he was and will be, and when the first picture of the new one came.
  let turning = null;
  const story = tellStory({
    video,
    stage,
    day,
    spark: find(".spark"),
    keep(was, will) {
      if (video.readyState < 2) return;
      gl.activeTexture(gl.TEXTURE1);
      take();
      gl.activeTexture(gl.TEXTURE0);
      turning = { was, will };
    },
  });
  const take = () => gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, video);

  function measure() {
    dpr = Math.min(devicePixelRatio, sharpness);
    const [width, height] = [canvas.clientWidth, canvas.clientHeight];
    canvas.width = Math.round(width * dpr);
    canvas.height = Math.round(height * dpr);
    front.width = canvas.width;
    front.height = Math.round(front.clientHeight * dpr);
    gl.viewport(0, 0, canvas.width, canvas.height);
    // Where he stands on his hill, and where in the corner; page.css says how tall that is.
    const on = stage.getBoundingClientRect();
    const tall = Math.min(on.height, (on.width / 330) * PICTURE.tall);
    hill = { x: on.left + on.width / 2, y: on.bottom + scrollY - 6, tall };
    // On a low screen part of the hill lies below the edge. That comes into view before he leaves.
    under = Math.max(0, scene.offsetHeight - innerHeight);
    const small = front.clientHeight / CORNER;
    corner = { x: width - small * 0.6, y: 18, tall: small };
    middles = pictures.map((picture) => picture.offsetTop + picture.offsetHeight / 2);
    night = find(".end").offsetTop;
    set.dpr(dpr);
    set.size(canvas.width, canvas.height);
  }

  /** How many pictures down the page somebody is. What comes after the last lies in the night that follows it. */
  function passed() {
    const middle = scrollY + innerHeight / 2;
    const end = Math.min(night + innerHeight / 2, document.documentElement.scrollHeight - innerHeight / 2);
    const stops = [[under + innerHeight / 2, 0], ...middles.map((at, index) => [at, index + 1]), [end, middles.length + 0.5]];
    return between(stops, middle);
  }

  function draw(now) {
    requestAnimationFrame(draw);
    const seconds = Math.min(0.1, (now - before) / 1000);
    // A phone that cannot keep up, over a second or two, gets a softer picture rather than a jerky one.
    pace += (Math.min(100, now - before) - pace) * 0.01;
    before = now;
    if (pace > 19 && sharpness > 1) {
      sharpness = Math.max(1, dpr * 0.75);
      pace = 16;
      measure();
    }

    // The film is on its way to another part, or a phone will not play it yet, or took the graphics away.
    if (video.readyState < 2 || gl.isContextLost()) return;

    if (!opened) {
      opened = now;
      page.classList.add("alive", "drawn");
      measure();
    }

    const gone = Math.min(1, Math.max(0, (scrollY - under) / (innerHeight * 0.6)));
    const far = gone * gone * (3 - 2 * gone);
    const here = Math.max(0, 1 - far * 2.4);
    // As long as the arrows can be seen they move the days, and after that scrolling does.
    const sun = story.step(seconds, here > 0 ? null : passed());
    page.style.setProperty("--here", here.toFixed(3));
    page.classList.toggle("away", here === 0);
    day.inert = here === 0;
    pictures.forEach((picture, index) => picture.style.setProperty("--off", Math.max(-1, Math.min(1, (middles[index] - scrollY) / innerHeight - 0.5)).toFixed(3)));
    take();
    if (turning && !video.seeking) turning.since ??= now;
    const turned = turning ? Math.min(1, (now - (turning.since ?? now)) / 320) : 1;
    if (turned === 1) turning = null;
    if (turning) {
      const amount = turned * turned * (3 - 2 * turned), height = turning.was + (turning.will - turning.was) * amount;
      set.turn(height / turning.will, height / turning.was, 40 - height * 1.62 * amount);
    } else set.turn(1, 0, 0);

    const warm = story.warmth();
    view.warm += (warm - view.warm) * (warm > view.warm ? 0.3 : 0.04);
    view.chill += (Math.max(0, 1 - warm * 1.15) - view.chill) * (warm > 0.5 ? 0.12 : 0.02);
    view.x += (view.toX - view.x) * 0.06;
    view.y += (view.toY - view.y) * 0.06;
    view.blow *= 0.96;
    view.wind += 0.25 + view.blow;
    // The view closes in on him while he is small and grey.
    view.near += (view.chill - view.near) * (warm > 0.5 ? 0.16 : 0.04);

    // The world grows and shrinks less than he does, so the hills stay hills and the sun stays in sight.
    const mix = (a, b) => a + (b - a) * far;
    const world = (hill.tall / PICTURE.tall) * mix(1, 0.75) * (1 + 0.12 * view.near * (1 - far)) * (1 + 0.01 * Math.sin(now / 2600));
    const tall = mix(hill.tall, corner.tall) * (1 + 0.5 * view.near * (1 - far));
    const x = mix(hill.x, corner.x) - view.x * 5 * world, y = mix(hill.y - Math.min(scrollY, under), innerHeight - corner.y) - view.y * 2 * world;
    const width = canvas.width / dpr;

    const awake = (now - opened) / 1000;
    // The light needs a second to the furthest corner. He is there sooner, and a little too large at first.
    const reach = Math.hypot(width, innerHeight) / (tall / PICTURE.tall) + 300;
    set.dawn(awake < 1 ? reach * awake * awake : 1e6);
    const grown = (rate) => Math.max(0.02, 1 - Math.exp(-7 * awake) * Math.cos(rate * awake));
    set.grown(grown(9), grown(11));
    set.time((now / 1000) % 1000);
    set.since(story.since(now));
    set.warm(view.warm);
    set.chill(view.chill);
    set.wind(view.wind);
    set.look(view.x, view.y);
    set.unit(world * dpr);
    set.body(tall / PICTURE.tall / world);
    set.feet(x * dpr, y * dpr);
    // It rises and sets behind the hills and is highest under the page's first line.
    const horizon = y - 120 * world, noon = Math.max(52, innerHeight * 0.085);
    set.up(sun.height);
    set.sun(width * (0.06 + 0.88 * sun.across) * dpr, (horizon + (noon - horizon) * (sun.height > 0 ? sun.height ** 0.8 : sun.height)) * dpr);
    gl.drawArrays(gl.TRIANGLES, 0, 3);
    // What is read passes behind him and his hill.
    front.style.opacity = far;
    if (far > 0) copy.drawImage(canvas, 0, Math.min(canvas.height, Math.round(innerHeight * dpr)) - front.height, front.width, front.height, 0, 0, front.width, front.height);
  }

  addEventListener("pointermove", (event) => {
    const x = (event.clientX / innerWidth) * 2 - 1;
    view.blow += Math.max(-1, Math.min(1, view.toX - x)) * 4;
    view.toX = x;
    view.toY = (event.clientY / innerHeight) * 2 - 1;
    page.style.setProperty("--look", x.toFixed(3));
  });
  // A phone may take the graphics away while somebody is in another app. The still picture stands in until he wakes again.
  canvas.addEventListener("webglcontextlost", (event) => {
    event.preventDefault();
    page.classList.remove("alive", "drawn");
  });
  canvas.addEventListener("webglcontextrestored", () => {
    set = prepare(gl);
    opened = undefined;
  });
  const watch = new ResizeObserver(measure);
  watch.observe(canvas);
  watch.observe(page);
  measure();
  requestAnimationFrame(draw);
}

/** Fetches a file whole and says on the way how much of it is there, from 0 to 1. */
async function hold(address, tell) {
  const answer = await fetch(address);
  if (!answer.ok) throw new Error(`${address}: ${answer.status}`);
  const size = Number(answer.headers.get("content-length")), parts = [], reader = answer.body.getReader();
  for (let held = 0, part; (part = await reader.read()), !part.done; ) {
    parts.push(part.value);
    held += part.value.length;
    if (size) tell(Math.min(1, held / size));
  }
  tell(1);
  return new Blob(parts, { type: answer.headers.get("content-type") });
}

/** Compiles the scene and returns a setter for each of its values. */
function prepare(gl) {
  const program = gl.createProgram();
  for (const [type, source] of [[gl.VERTEX_SHADER, VERTEX], [gl.FRAGMENT_SHADER, FRAGMENT]]) {
    const shader = gl.createShader(type);
    gl.shaderSource(shader, source);
    gl.compileShader(shader);
    if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(shader));
    gl.attachShader(program, shader);
  }
  gl.linkProgram(program);
  gl.useProgram(program);
  gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
  gl.enableVertexAttribArray(gl.getAttribLocation(program, "at"));
  gl.vertexAttribPointer(gl.getAttribLocation(program, "at"), 2, gl.FLOAT, false, 0, 0);
  for (const [unit, name] of [[1, "last"], [0, "film"]]) {
    gl.activeTexture(gl.TEXTURE0 + unit);
    gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
    for (const [name, value] of [["WRAP_S", "CLAMP_TO_EDGE"], ["WRAP_T", "CLAMP_TO_EDGE"], ["MIN_FILTER", "LINEAR"], ["MAG_FILTER", "LINEAR"]])
      gl.texParameteri(gl.TEXTURE_2D, gl[`TEXTURE_${name}`], gl[value]);
    gl.uniform1i(gl.getUniformLocation(program, name), unit);
  }

  // The scene wears the app's named colors, like the rest of the page.
  const named = { night: "background", ember: "outer", flame: "middle", glow: "belly", ice: "ice", snowlight: "ice_ledge" };
  const styles = getComputedStyle(document.documentElement);
  for (const [name, color] of Object.entries(named)) {
    const hex = styles.getPropertyValue(`--mo_icon_${color}`).trim();
    gl.uniform3f(gl.getUniformLocation(program, name), ...[1, 3, 5].map((at) => parseInt(hex.slice(at, at + 2), 16) / 255));
  }
  const setter = (name) => {
    const place = gl.getUniformLocation(program, name);
    return (...value) => gl[`uniform${value.length}f`](place, ...value);
  };
  return Object.fromEntries(["size", "feet", "look", "sun", "unit", "body", "time", "warm", "chill", "since", "wind", "dpr", "up", "dawn", "grown", "turn"].map((name) => [name, setter(name)]));
}
