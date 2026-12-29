// Mo on his hill. He is the only light there is: left alone he goes grey and the night freezes over,
// and one ticked day sets him alight again. His acting is a film (mo.mp4), the world is drawn here.

// The parts of the film in seconds, as website_film.py cut it.
const FILM = { wait: 7.6667, waitEnds: 10.8667, revive: 11.1333, leap: 11.6333 };
// When a day of the week goes by unticked while he is neglected.
const MISSED_AT = [2.5, 5.2, 7.2];
// How warm he is through the film: [second, warmth].
const WARMTH = [[0, 1], [2.4, 1], [4.2, 0.72], [5.4, 0.62], [6.2, 0.38], [7.2, 0.3], [7.9, 0], [11.25, 0], [11.55, 1.5], [12.8, 1.1], [14, 1]];

// The film's picture in his own units, and where his feet are in it.
const PICTURE = { width: 480, height: 562, feet: [240, 536], tall: 400 };

const VERTEX = "attribute vec2 at; void main() { gl_Position = vec4(at, 0.0, 1.0); }";

const FRAGMENT = `
precision highp float;
uniform vec2 size, feet, look;
uniform float unit, time, warm, chill, since, wind, dpr;
uniform sampler2D film;
uniform vec3 night, ember, flame, glow, ice, snowlight;

float hash(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float noise(vec2 p) {
  vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}
float ridge(float x) { return noise(vec2(x, 0.0)) * 0.6 + noise(vec2(x * 2.3, 7.0)) * 0.28 + noise(vec2(x * 6.1, 3.0)) * 0.12; }

// Flakes of one depth: they fall, sway and are blown about by whoever moves over the page.
float flakes(vec2 p, float cell, float speed, float seed) {
  p.x += wind * speed * 0.6 + sin(time * 0.6 + p.y / cell * 0.7 + seed) * cell * 0.25;
  p.y -= time * speed;
  vec2 i = floor(p / cell), f = fract(p / cell);
  float h = hash(i + seed);
  vec2 at = vec2(0.25 + 0.5 * h, 0.25 + 0.5 * hash(i + seed + 9.0));
  float r = (0.035 + 0.05 * hash(i + seed + 4.0));
  return smoothstep(r, r * 0.35, length(f - at)) * step(0.45, h);
}

void main() {
  vec2 p = vec2(gl_FragCoord.x, size.y - gl_FragCoord.y);
  // In his units from his feet, so the world keeps its proportions on every screen.
  vec2 q = (p - feet) / unit;
  vec2 heart = vec2(0.0, -150.0);
  float away = length((q - heart) * vec2(1.0, 1.1));

  // The heat goes out from him as a ring when the day is ticked, and melts what it passes.
  float front = since * 1500.0;
  float reached = since < 0.0 ? 1.0 : smoothstep(front, front - 260.0, away);
  float heat = warm * reached;
  float cold = mix(1.0, chill, reached);
  float ring = since < 0.0 ? 0.0 : exp(-pow((away - front) / 90.0, 2.0)) * exp(-since * 1.6);

  float flicker = 0.93 + 0.07 * noise(vec2(time * 7.0, 1.0)) + 0.05 * noise(vec2(time * 17.0, 5.0));
  float light = heat * flicker;

  // Sky, stars, and a cold band of light behind the hills.
  float high = clamp(-q.y / 900.0, 0.0, 1.0);
  vec3 colour = mix(mix(night, snowlight, 0.30 * cold + 0.10), night * 0.55, smoothstep(0.0, 0.75, high));
  vec2 s = (q + look * 6.0) / 26.0;
  float star = hash(floor(s) + 3.0);
  colour += ice * smoothstep(0.09, 0.0, length(fract(s) - 0.5)) * step(0.93, star) * (0.35 + 0.35 * sin(time * (1.0 + star * 2.0) + star * 90.0)) * high * 1.6;
  colour += (ember * 0.62 + flame * 0.16) * light * exp(-away / 120.0);
  colour += ember * 0.10 * light * exp(-away / 420.0);

  // Three ranges, each nearer one moving further when the view does.
  for (int k = 0; k < 3; k++) {
    float d = float(k);
    float x = q.x + look.x * (10.0 + 16.0 * d);
    float top = -190.0 + d * 62.0 + look.y * (4.0 + 5.0 * d) - (ridge(x / (330.0 - d * 60.0) + 11.0 * d + 3.0) - 0.42) * (330.0 - d * 90.0);
    float in_ = smoothstep(-1.0, 1.0, q.y - top);
    float deep = q.y - top;
    vec3 slope = mix(night, snowlight, 0.26 - 0.055 * d) * (1.0 - 0.35 * smoothstep(0.0, 260.0, deep));
    slope += snowlight * 0.22 * exp(-deep / 10.0) * (0.55 + 0.45 * cold);
    slope += (ember * 0.36 + flame * 0.30) * light * exp(-away / (150.0 + 45.0 * d)) * (0.32 + 1.25 * exp(-deep / 20.0));
    colour = mix(colour, slope, in_);
  }

  // The hill he stands on.
  float x = q.x + look.x * 2.0;
  float top = -7.0 + x * x / 5200.0 + (noise(vec2(x / 60.0, 2.0)) - 0.5) * 9.0 * smoothstep(60.0, 220.0, abs(x));
  float deep = q.y - top;
  float grain = noise(q * vec2(0.05, 0.16)) * 0.6 + noise(q * vec2(0.17, 0.5)) * 0.4;
  float floorAway = length(vec2(q.x, max(deep, 0.0) * 2.4));
  vec3 snow = mix(night, snowlight, 0.36 + 0.12 * (grain - 0.5) + 0.05 * cold);
  snow += snowlight * 0.25 * exp(-max(deep, 0.0) / 7.0);
  snow += (ember * 0.55 + flame * 0.50 + glow * 0.16 * exp(-floorAway / 90.0)) * light * exp(-floorAway / 165.0) * (0.8 + 0.5 * (grain - 0.5));
  float glint = step(0.985, hash(floor(p / (2.0 * dpr)))) * (0.5 + 0.5 * sin(time * 2.0 + p.x));
  snow += mix(ice, glow, clamp(light, 0.0, 1.0)) * glint * 0.28 * exp(-floorAway / 260.0);
  // It sinks into the page's own ground, where the words are.
  snow = mix(snow, night, smoothstep(20.0, 210.0, deep) * 0.86);
  colour = mix(colour, snow, smoothstep(-1.0, 1.0, deep));
  colour += mix(ember, flame, 0.4) * ring * 0.6;

  // Mo: his colours above, how solid he is below.
  vec2 m = (q + vec2(${PICTURE.feet[0]}.0, ${PICTURE.feet[1]}.0)) / vec2(${PICTURE.width}.0, ${PICTURE.height}.0);
  if (m.x > 0.0 && m.x < 1.0 && m.y > 0.004 && m.y < 0.996) {
    // Four looks to a pixel: the film is larger than he is on most screens.
    vec3 body = vec3(0.0);
    float solid = 0.0;
    vec2 dot_ = 0.25 / (unit * vec2(${PICTURE.width}.0, ${PICTURE.height}.0));
    for (int k = 0; k < 4; k++) {
      vec2 n = clamp(m + dot_ * vec2(mod(float(k), 2.0) * 2.0 - 1.0, k < 2 ? -1.0 : 1.0), 0.004, 0.996);
      float a = texture2D(film, vec2(n.x, 0.5 + n.y * 0.5)).r;
      body += texture2D(film, vec2(n.x, n.y * 0.5)).rgb * step(0.03, a) * 0.25;
      solid += smoothstep(0.03, 0.97, a) * 0.25;
    }
    // What flies off him is gone before it reaches the edge of his picture.
    float inside = smoothstep(0.0, 0.10, m.x) * smoothstep(1.0, 0.90, m.x) * smoothstep(0.0, 0.10, m.y);
    colour = colour * (1.0 - solid * inside) + body * inside;
  }

  // Snow in front of him and behind; it melts where he is warm.
  vec2 f = q + look * 30.0;
  float melt = 1.0 - clamp(heat * 1.25 * exp(-away / 330.0), 0.0, 1.0);
  float falling = flakes(f, 46.0, 46.0, 1.0) * 0.55 + flakes(f * 1.0 + 17.0, 78.0, 78.0, 5.0) * 0.75 + flakes(q + look * 70.0, 150.0, 140.0, 8.0) * 0.5;
  colour += mix(ice, vec3(1.0), 0.4) * falling * melt * (0.10 + 0.80 * cold);

  // Sparks that rise from him while he burns.
  vec2 e = q + vec2(sin(time * 1.3 + q.y * 0.03) * 12.0, time * 85.0);
  vec2 cell = floor(e / 44.0);
  float spark = smoothstep(0.075, 0.0, length(fract(e / 44.0) - 0.25 - 0.5 * vec2(hash(cell), hash(cell + 5.0)))) * step(0.80, hash(cell + 2.0));
  colour += flame * spark * light * exp(-pow(q.x / 170.0, 2.0)) * smoothstep(20.0, -60.0, q.y) * smoothstep(-620.0, -250.0, q.y) * 1.3;

  // Frost grows in from the edges of the glass.
  vec2 g = p / dpr;
  vec2 edge = min(g, size / dpr - g);
  // Less of it at the bottom, where the words are.
  float near = min(edge.x, g.y < size.y / dpr * 0.5 ? edge.y * 1.15 : edge.y * 2.6);
  float reach = 95.0 * cold * cold * cold;
  if (near < reach + 40.0) {
    vec2 c = g / 21.0;
    float fern = abs(noise(c + noise(c * 0.6) * 3.0) - 0.5) * 2.0;
    fern = pow(1.0 - fern, 3.0) * 0.7 + noise(g / 5.0) * 0.3;
    float grown = smoothstep(reach, 0.0, near + fern * -34.0 + 26.0);
    colour = mix(colour, mix(snowlight, vec3(1.0), 0.25 + 0.5 * fern), grown * (0.18 + 0.5 * fern) * cold);
  }

  gl_FragColor = vec4(colour + (hash(p + time) - 0.5) / 128.0, 1.0);
}`;

export async function openScene(scene) {
  if (matchMedia("(prefers-reduced-motion: reduce)").matches) return;
  const canvas = scene.querySelector("canvas");
  const video = scene.querySelector("video");
  const stage = scene.querySelector(".stage");
  const week = scene.querySelector(".week");
  const gl = canvas.getContext("webgl", { alpha: false, antialias: false, powerPreference: "low-power" });
  if (!gl) return;

  // Held whole, so a jump to another part of it never waits for the network.
  const film = await fetch(video.dataset.film);
  if (!film.ok) return;
  video.src = URL.createObjectURL(await film.blob());

  const set = prepare(gl);
  const story = tellStory(video, week, stage);
  const view = { x: 0, y: 0, toX: 0, toY: 0, wind: 0, blow: 0, near: 0, warm: 1, chill: 0 };
  let feet, unit, visible = true, sharpness = innerWidth < 700 ? 2 : 1.5, before = 0, slow = 0;

  function measure() {
    const dpr = Math.min(devicePixelRatio, sharpness);
    const box = scene.getBoundingClientRect(), on = stage.getBoundingClientRect();
    canvas.width = Math.round(box.width * dpr);
    canvas.height = Math.round(box.height * dpr);
    gl.viewport(0, 0, canvas.width, canvas.height);
    unit = Math.min(on.height / PICTURE.tall, on.width / 330) * dpr;
    feet = [(on.left - box.left + on.width / 2) * dpr, (on.bottom - box.top - 6) * dpr];
    set.dpr(dpr);
    set.size(canvas.width, canvas.height);
  }

  function draw(now) {
    if (!visible) return;
    requestAnimationFrame(draw);
    story.step();
    // A phone that cannot keep up gets a softer picture rather than a jerky one.
    slow = now - before > 24 && now - before < 200 ? slow + 1 : Math.max(0, slow - 1);
    before = now;
    if (slow > 40 && sharpness > 0.75) {
      sharpness = Math.min(devicePixelRatio, sharpness) * 0.75;
      slow = 0;
      measure();
    }
    if (video.readyState < 2) return;
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, video);

    const warm = along(WARMTH, video.currentTime);
    view.warm += (warm - view.warm) * (warm > view.warm ? 0.3 : 0.04);
    view.chill += (Math.max(0, 1 - warm * 1.15) - view.chill) * (warm > 0.5 ? 0.12 : 0.02);
    view.x += (view.toX - view.x) * 0.06;
    view.y += (view.toY - view.y) * 0.06;
    view.blow *= 0.96;
    view.wind += 0.25 + view.blow;
    // The view closes in on him while he is small and grey.
    view.near += (view.chill - view.near) * (warm > 0.5 ? 0.16 : 0.04);
    const zoom = unit * (1 + 0.5 * view.near) * (1 + 0.01 * Math.sin(now / 2600));

    set.time((now / 1000) % 1000);
    set.since(story.since(now));
    set.warm(view.warm);
    set.chill(view.chill);
    set.wind(view.wind);
    set.look(view.x, view.y);
    set.unit(zoom);
    set.feet(feet[0] - view.x * 5 * zoom, feet[1] - view.y * 2 * zoom);
    gl.drawArrays(gl.TRIANGLES, 0, 3);
    scene.classList.add("drawn");
  }

  scene.addEventListener("pointermove", (event) => {
    const x = (event.clientX / innerWidth) * 2 - 1;
    view.blow += Math.max(-1, Math.min(1, view.toX - x)) * 4;
    view.toX = x;
    view.toY = (event.clientY / innerHeight) * 2 - 1;
  });
  new ResizeObserver(measure).observe(scene);
  week.hidden = false;
  measure();
  // Nothing is drawn or played while the scene is scrolled away.
  new IntersectionObserver(([entry]) => {
    const was = visible;
    visible = entry.isIntersecting;
    story.pause(!visible);
    if (visible && !was) requestAnimationFrame(draw);
  }).observe(scene);
  requestAnimationFrame(draw);
}

/** The week and the film together: days go by, he goes grey and waits, and a tick brings him back. */
function tellStory(video, week, stage) {
  const days = [...week.querySelectorAll("i")];
  const button = week.querySelector("button");
  let open = 0, missed = 0, revived = false, tickedAt = -1e9;

  const show = () => week.style.setProperty("--open", open);
  function pass(mark) {
    days[open].className = mark;
    open += 1;
    if (open === days.length) {
      days.forEach((day) => (day.className = ""));
      open = 0;
    }
  }
  function tick() {
    if (revived) return;
    revived = true;
    // His heat goes out when he flares, which in the grey is a moment after the tick.
    const grey = video.currentTime >= FILM.wait - 0.3;
    tickedAt = performance.now() + (grey ? 380 : 0);
    days[open].className = "kept";
    button.style.visibility = "hidden";
    video.currentTime = grey ? FILM.revive : FILM.leap;
    video.play();
  }
  button.addEventListener("click", tick);
  stage.addEventListener("click", tick);
  video.addEventListener("ended", begin);
  function begin() {
    if (revived) pass("kept");
    revived = false;
    missed = 0;
    button.style.visibility = "";
    show();
    video.currentTime = 0;
    video.play();
  }
  show();
  // A phone that saves power may refuse. The still picture stays, and a tick is a tap that may play.
  video.play().catch(() => {});

  return {
    step() {
      const at = video.currentTime;
      if (revived || video.seeking) return;
      if (missed < MISSED_AT.length && at >= MISSED_AT[missed]) {
        missed += 1;
        pass("missed");
        show();
      }
      if (at >= FILM.waitEnds) video.currentTime = FILM.wait + (at - FILM.waitEnds);
    },
    since: (now) => (now >= tickedAt && now - tickedAt < 4000 ? (now - tickedAt) / 1000 : -1),
    pause: (away) => (away ? video.pause() : video.play().catch(() => {})),
  };
}

function along(keys, at) {
  const next = keys.findIndex(([when]) => when > at);
  if (next < 1) return keys[next < 0 ? keys.length - 1 : 0][1];
  const [from, a] = keys[next - 1], [to, b] = keys[next];
  return a + ((b - a) * (at - from)) / (to - from);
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
  gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
  for (const [name, value] of [["WRAP_S", "CLAMP_TO_EDGE"], ["WRAP_T", "CLAMP_TO_EDGE"], ["MIN_FILTER", "LINEAR"], ["MAG_FILTER", "LINEAR"]])
    gl.texParameteri(gl.TEXTURE_2D, gl[`TEXTURE_${name}`], gl[value]);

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
  return Object.fromEntries(["size", "feet", "look", "unit", "time", "warm", "chill", "since", "wind", "dpr"].map((name) => [name, setter(name)]));
}
