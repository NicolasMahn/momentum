const film = document.querySelector("video");
// A loop that runs for more than five seconds needs a way to stop it.
film.addEventListener("click", () => (film.paused ? film.play() : film.pause()));
if (matchMedia("(prefers-reduced-motion: reduce)").matches) {
  film.autoplay = false;
  film.pause();
}

const steps = [...document.querySelectorAll(".test li")];
if (steps.length) {
  const light = (next) => steps.forEach((step) => step.classList.toggle("next", step === next));
  const reached = steps.find((step) => `#${step.id}` === location.hash);
  if (reached) light(reached);

  // Each step opens a tab of its own, so this one waits with the next step lit. The address keeps
  // the place for a phone that drops the waiting tab and loads it again; nothing is stored.
  steps.forEach((step, index) =>
    step.querySelector("a").addEventListener("click", () => {
      const next = steps[index + 1];
      if (!next) return;
      history.replaceState(null, "", `#${next.id}`);
      light(next);
    }),
  );

  // Google refuses to sign people in inside another app's own browser window.
  if (/; wv\)|LinkedInApp|Instagram|FBAN|FBAV/.test(navigator.userAgent)) {
    const notice = document.querySelector(".in-app");
    notice.hidden = false;
    light(null);
    if (/Android/.test(navigator.userAgent)) {
      const { host, pathname } = location;
      notice.querySelector("a").href =
        `intent://${host}${pathname}#Intent;scheme=https;action=android.intent.action.VIEW;category=android.intent.category.BROWSABLE;end`;
    }
  }
}
