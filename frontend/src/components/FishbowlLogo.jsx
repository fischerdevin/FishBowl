'use client';

import React, { useEffect, useId, useRef } from 'react';

const HOME = { x: 189, y: 229, angle: 0, facing: 1, size: 1 };
const TRICK = [
  // Time in ms, center x/y, rotation in degrees, horizontal turn, scale.
  [0,    189, 229,    0,  1,    1],
  [150,  213, 238,   18,  0.85, 0.97],
  [310,  209, 255,   -8, -0.6,  0.92],
  [470,  172, 249,  -13, -1,    0.91],
  [600,  150, 232,   -9, -0.35, 0.94],
  [740,  162, 223,  -15,  0.76, 0.98],
  [850,  170, 233,  -17,  1,    0.94],
  [950,  184, 184,  -49,  1,    1],
  [1070, 204, 105,  -90,  1,    1],
  [1200, 207,  66, -177,  1,    1],
  [1330, 198, 114, -253,  1,    1],
  [1440, 191, 193, -306,  1,    1],
  [1530, 187, 244, -345,  1,    0.92],
  [1630, 184, 252, -360,  1,    0.96],
  [1950, 189, 229, -360,  1,    1],
];
const TRICK_DURATION = TRICK[TRICK.length - 1][0];
const clamp = (value) => Math.max(0, Math.min(1, value));
const mix = (from, to, progress) => from + (to - from) * progress;

function trickPose(time) {
  const next = TRICK.findIndex(([at]) => at > time);
  if (next < 1) return HOME;

  const [start, x1, y1, angle1, facing1, size1] = TRICK[next - 1];
  const [end, x2, y2, angle2, facing2, size2] = TRICK[next];
  const progress = (time - start) / (end - start);
  return {
    x: mix(x1, x2, progress),
    y: mix(y1, y2, progress),
    angle: mix(angle1, angle2, progress),
    facing: mix(facing1, facing2, progress),
    size: mix(size1, size2, progress),
  };
}

export default function FishbowlLogo({
  className = 'block h-auto w-full',
  iconOnly = false,
  label = 'Fishbowl',
}) {
  const id = 'fishbowl-' + useId().replace(/[^\w-]/g, (char) =>
    '_' + char.codePointAt(0).toString(16) + '_',
  );
  const svgRef = useRef(null);
  const pendingHover = useRef(false);
  const hovering = useRef(false);

  function handlePointerEnter(event) {
    if (event.pointerType !== 'mouse' && event.pointerType !== 'pen') return;
    hovering.current = true;
    pendingHover.current = true;
  }

  function handlePointerLeave() {
    hovering.current = false;
    pendingHover.current = false;
  }

  useEffect(() => {
    const svg = svgRef.current;
    const fish = svg.querySelector('[data-part="fish"]');
    const shadow = svg.querySelector('[data-part="shadow"]');
    const splash = svg.querySelector('[data-part="splash"]');
    const ripples = svg.querySelector('[data-part="ripples"]');
    const bubbles = [...svg.querySelectorAll('[data-bubble]')];
    const preference = window.matchMedia('(prefers-reduced-motion: reduce)');
    let frame = 0;
    let trickStart = null;
    let idleSince = 0;

    function drawFish(pose) {
      const { x, y, angle, facing, size } = pose;
      fish.setAttribute('transform', `translate(${x} ${y}) rotate(${angle}) scale(${size * facing} ${size})`);
    }

    function drawShadow(pose) {
      const altitude = clamp((221 - pose.y) / 135);
      shadow.setAttribute('cx', 180 + (pose.x - HOME.x) * .6);
      shadow.setAttribute('rx', 60 - 34 * altitude);
      shadow.setAttribute('ry', 9 - 5 * altitude);
      shadow.setAttribute('opacity', .62 * (1 - altitude));
    }

    function drawWater(trickTime) {
      const splashAge = trickTime - 1500;
      const splashProgress = clamp(splashAge / 290);
      const height = .22 + 1.05 * Math.sin(Math.PI * splashProgress);
      splash.setAttribute('transform', `translate(0 260) scale(1 ${height}) translate(0 -260)`);
      splash.setAttribute('opacity', clamp(splashAge / 75) * (1 - splashProgress));

      const rippleAge = trickTime - 1515;
      const rippleProgress = clamp(rippleAge / 435);
      const spread = .65 + .8 * rippleProgress;
      ripples.setAttribute('transform', `translate(180 259) scale(${spread}) translate(-180 -259)`);
      ripples.setAttribute('opacity', clamp(rippleAge / 65) * (1 - rippleProgress));
    }

    function drawBubbles(time, show) {
      const cycle = time % 2900;
      bubbles.forEach((bubble, index) => {
        const age = cycle - index * 330;
        const rise = clamp(age / 1950);
        const alpha = clamp(age / 185) * (1 - clamp((age - 1390) / 560));
        const drift = Math.sin(rise * Math.PI * 2 + index * 1.25) * 3;
        bubble.setAttribute('transform', `translate(${drift} ${20 - 41 * rise})`);
        bubble.setAttribute('opacity', show ? .91 * alpha : 0);
      });
    }

    function animate(now) {
      if (pendingHover.current) {
        pendingHover.current = false;
        if (trickStart === null) trickStart = now;
      }

      let pose = HOME;
      let trickTime = -1;
      if (trickStart !== null) {
        trickTime = now - trickStart;
        if (trickTime < TRICK_DURATION) {
          pose = trickPose(trickTime);
        } else {
          trickStart = null;
          idleSince = now;
        }
      }

      drawFish(pose);
      drawShadow(pose);
      drawWater(trickTime);
      drawBubbles(now - idleSince, trickStart === null && !hovering.current);
      frame = requestAnimationFrame(animate);
    }

    function syncMotion() {
      cancelAnimationFrame(frame);
      pendingHover.current = false;
      trickStart = null;
      idleSince = performance.now();
      drawFish(HOME);
      drawShadow(HOME);
      drawWater(-1);

      if (preference.matches) {
        bubbles.forEach((bubble) => {
          bubble.removeAttribute('transform');
          bubble.setAttribute('opacity', '.85');
        });
      } else {
        frame = requestAnimationFrame(animate);
      }
    }

    syncMotion();
    preference.addEventListener('change', syncMotion);
    return () => {
      cancelAnimationFrame(frame);
      preference.removeEventListener('change', syncMotion);
    };
  }, []);

  return (
    <svg
      ref={svgRef}
      xmlns="http://www.w3.org/2000/svg"
      viewBox={iconOnly ? '20 5 323 352' : '20 5 950 352'}
      className={className}
      width={iconOnly ? 323 : 950}
      height={352}
      role={label ? 'img' : undefined}
      aria-label={label || undefined}
      aria-hidden={label ? undefined : true}
      onPointerEnter={handlePointerEnter}
      onPointerLeave={handlePointerLeave}
      onPointerCancel={handlePointerLeave}
    >
      <defs>
    <linearGradient id={`${id}-glass`} x1="0" x2="100%" y1="0" y2="100%">
      <stop stopColor="#07505a"/>
      <stop offset="1" stopColor="#032831"/>
    </linearGradient>
    <linearGradient id={`${id}-water`} x2="0" y2="100%">
      <stop stopColor="#03adc3"/>
      <stop offset="1" stopColor="#079fb3"/>
    </linearGradient>
    <linearGradient id={`${id}-orange`} x2="0" y2="100%">
      <stop stopColor="#ffab2e"/>
      <stop offset=".54" stopColor="#fb890a"/>
      <stop offset="1" stopColor="#db6103"/>
    </linearGradient>
    <linearGradient id={`${id}-ivory`} x2="0" y2="100%">
      <stop stopColor="#fffef3"/>
      <stop offset="1" stopColor="#f0e0c9"/>
    </linearGradient>
    <clipPath id={`${id}-interior`}>
      <path d="M99 123c46 14 116 14 162 0 29 23 50 54 50 92 0 67-57 118-130 118S51 282 51 215c0-38 19-70 48-92Z"/>
    </clipPath>
      </defs>
  <g>
    <path d="M81 115c-9-5-15-11-15-18 0-20 51-35 115-35s114 15 114 35c0 7-6 13-15 18 32 24 52 59 52 100 0 75-65 135-151 135S30 290 30 215c0-41 20-76 51-100Z" fill="#fbfcfb" stroke="#06343a" strokeWidth="6"/>
    <path d="M99 123c46 14 116 14 162 0 29 23 50 54 50 92 0 67-57 118-130 118S51 282 51 215c0-38 19-70 48-92Z" fill={`url(#${id}-glass)`}/>
    <ellipse cx="181" cy="99" rx="93" ry="21" fill={`url(#${id}-glass)`}/>
    <g clipPath={`url(#${id}-interior)`}>
      <path d="M39 251c43-27 73-20 117-6 62 20 103 5 170-6v112H39Z" fill={`url(#${id}-water)`}/>
      <path d="M39 251c43-27 73-20 117-6 62 20 103 5 170-6l-1 12c-62 4-108 26-173 8-40-12-70-14-112 10Z" fill="#20cbd6" opacity=".74"/>
      <ellipse data-part="shadow" cx="180" cy="298" rx="60" ry="9" fill="#005663" opacity=".62"/>
      <g fill="#8ce1e7" stroke="#cbf8f8" strokeWidth=".75">
        <circle data-bubble="0" cx="261" cy="201" r="5" opacity=".85"/>
        <circle data-bubble="1" cx="270" cy="177" r="7" opacity=".85"/>
        <circle data-bubble="2" cx="258" cy="153" r="10" opacity=".85"/>
      </g>
      <g data-part="ripples" opacity="0" fill="none" stroke="#99f3f2" strokeWidth="2.8">
        <ellipse cx="180" cy="259" rx="31" ry="7"/>
        <ellipse cx="180" cy="259" rx="49" ry="12" opacity=".55"/>
      </g>
    </g>
    <g data-part="fish" transform="translate(189 229)">
      <g transform="scale(.60) translate(-137 -87)" strokeLinecap="round" strokeLinejoin="round">
        <path d="M80 60c-14-12-13-32 0-43 17-15 51-13 77 13l-11 26Z" fill={`url(#${id}-orange)`} stroke="#09262a" strokeWidth="10"/>
        <path d="M82 53C65 30 84 10 107 14c14 1 30 9 44 18" fill="none" stroke="#fff9e9" strokeWidth="4"/>
        <path d="M81 119c-10 13-12 26-2 33 11 8 27 4 39-15m26-3c-10 8-13 20-4 24 12 6 28 0 35-12l4-10" fill={`url(#${id}-orange)`} stroke="#09262a" strokeWidth="7"/>
        <path d="M76 58C52 34 28 30 17 45 1 63 28 85 24 99c-4 15-18 29-10 41 14 21 46 6 67-14Z" fill="#08272b" stroke="#fff8e9" strokeWidth="5.5"/>
        <path d="M77 70C58 53 36 44 29 54c-9 11 7 31 7 42 1 12-13 26-8 35 7 14 37-1 50-14Z" fill={`url(#${id}-orange)`}/>
        <path d="M76 65c20-10 49-36 90-37 41-2 77 18 91 47 8 17-15 43-40 56-29 15-65 16-99 9-19-4-32-10-43-18-7-23-10-41 1-57Z" fill={`url(#${id}-orange)`} stroke="#09262a" strokeWidth="6"/>
        <path d="M89 58c-5 12 18 25 21 50 2 10 1 20-3 28l-16-5-16-9c2-18-5-34-7-47Z" fill={`url(#${id}-ivory)`} stroke="#09262a" strokeWidth="5"/>
        <path d="M164 29c-11 10-16 26-12 41 4 19 20 35 29 51 4 6 7 13 7 20-16 3-35 4-53 1 8-12 6-25 0-38-9-17-18-34-13-50 3-10 8-15 14-19Z" fill={`url(#${id}-ivory)`} stroke="#09262a" strokeWidth="5.5"/>
        <path d="M137 91c-15-5-20 8-16 20 5 15 28 18 38 5 9-13-5-19-22-25Z" fill={`url(#${id}-orange)`} stroke="#09262a" strokeWidth="5.5"/>
        <path d="M165 32c35-4 70 14 85 35" fill="none" stroke="#ffd37a" strokeWidth="3"/>
        <circle cx="205" cy="74" r="12.5" fill="#082c33"/>
        <circle cx="209" cy="70" r="4.1" fill="#fffdf1"/>
        <path d="M227 88c12 1 22-3 28-8-5 7-17 11-28 8Z" fill="#162c2d"/>
      </g>
    </g>
    <g data-part="splash" opacity="0" fill="#69e4e9" stroke="#14aebf" strokeWidth="1.8" strokeLinejoin="round">
      <path d="M180 260c-17-3-23-11-31-22-7-10-14-12-18-8-6 6 6 17 13 22-13-7-25-9-28-3-3 7 17 12 34 15 20 3 40 3 59 0 16-3 35-8 32-15-3-6-15-4-28 3 7-5 19-16 13-22-4-4-11-2-18 8-8 11-14 19-28 22Z"/>
      <ellipse cx="112" cy="230" rx="4" ry="6" transform="rotate(-32 112 230)"/>
      <ellipse cx="242" cy="223" rx="4" ry="7" transform="rotate(36 242 223)"/>
      <circle cx="218" cy="215" r="3.5"/>
      <circle cx="142" cy="214" r="3"/>
    </g>
  </g>
      {!iconOnly && (
  <path transform="translate(345 133)" fill="#fff" fillRule="evenodd" stroke="#062d34" strokeWidth="3" strokeLinejoin="round" paintOrder="stroke fill"
    d="M136.3 123.6 C125.2 120.9 116.0 114.2 116.0 109.0 C116.1 106.4 122.9 98.1 125.5 97.4 C127.3 96.9 129.1 97.5 131.8 99.3 C137.5 103.3 142.4 105.0 148.0 105.0 C152.1 105.0 153.6 104.5 155.5 102.5 C158.6 99.5 158.6 98.8 155.8 95.6 C154.3 94.0 150.5 92.2 144.5 90.5 C123.8 84.3 117.1 77.1 118.2 62.5 C119.2 50.2 127.4 42.6 142.3 40.0 C154.5 37.8 170.5 42.1 176.4 49.0 C179.5 52.8 179.0 54.6 173.0 60.5 L168.1 65.3 162.1 62.1 C151.7 56.6 141.9 57.1 141.2 63.2 C140.8 66.6 143.1 68.1 154.1 71.9 C170.9 77.5 177.1 82.1 179.6 90.7 C182.3 100.1 179.8 110.1 173.3 116.1 C165.1 123.8 149.9 126.9 136.3 123.6 Z M312.6 123.1 C309.4 122.0 305.5 120.0 304.1 118.6 C300.9 115.5 300.0 115.4 300.0 117.9 C300.0 121.8 297.4 123.0 289.0 123.0 C276.0 123.0 277.0 127.7 277.0 64.9 L277.0 12.1 279.4 9.3 C281.5 6.9 282.6 6.5 288.7 6.2 C295.0 5.8 295.9 6.0 298.6 8.3 L301.5 10.8 301.8 29.4 C302.0 40.1 302.5 48.0 303.1 48.0 C303.6 48.0 304.0 47.6 304.0 47.2 C304.0 46.7 306.4 45.0 309.2 43.4 C314.1 40.7 315.3 40.5 324.5 40.5 C333.9 40.5 334.9 40.7 340.8 43.8 C348.7 47.9 354.1 53.5 358.1 61.6 C364.3 74.2 364.3 89.6 358.0 102.9 C350.0 119.8 329.8 128.8 312.6 123.1 Z M329.8 100.3 C334.6 96.4 337.3 90.8 337.8 83.9 C338.3 77.0 336.8 72.0 332.7 67.4 C328.7 62.7 325.1 61.0 319.4 61.0 C306.3 61.0 297.9 75.2 302.1 90.3 C303.3 94.8 308.3 100.8 312.5 102.7 C317.3 104.9 325.6 103.7 329.8 100.3 Z M400.1 123.4 C387.8 120.1 378.3 112.1 372.7 100.2 C369.7 93.9 369.5 92.9 369.5 81.9 C369.5 70.6 369.6 70.2 373.2 62.8 C377.7 53.8 383.5 48.0 392.5 43.9 C408.7 36.3 426.3 38.2 440.7 49.0 C450.7 56.6 456.0 67.9 456.0 81.8 C456.0 98.5 448.9 111.1 434.9 119.3 C425.9 124.6 410.9 126.3 400.1 123.4 Z M419.3 102.6 C435.2 96.0 435.4 68.0 419.7 62.1 C415.1 60.3 406.9 60.8 403.4 62.9 C393.1 69.2 390.1 84.8 397.1 95.4 C402.1 102.9 411.4 105.9 419.3 102.6 Z M7.0 121.0 C5.1 119.1 5.0 117.7 5.0 66.5 C5.0 15.3 5.1 13.9 7.0 12.0 C8.9 10.1 10.3 10.0 40.0 10.0 C70.5 10.0 70.9 10.0 73.0 12.2 C74.6 13.9 75.0 15.7 75.0 21.2 C75.0 27.2 74.7 28.4 72.5 30.5 C70.1 33.0 70.0 33.0 50.5 33.0 L31.0 33.0 31.0 44.0 L31.0 55.0 47.9 55.0 C63.4 55.0 64.9 55.2 67.4 57.1 C69.8 58.9 70.0 59.8 70.0 66.0 C70.0 71.2 69.6 73.3 68.1 75.1 C66.2 77.4 65.7 77.5 48.6 77.8 L31.0 78.1 31.0 97.9 C31.0 116.4 30.9 117.9 28.9 120.4 C27.0 122.9 26.4 123.0 17.9 123.0 C10.3 123.0 8.7 122.7 7.0 121.0 Z M86.4 120.9 C84.6 118.9 84.5 116.6 84.2 82.6 C83.9 47.0 84.0 46.3 86.0 43.7 C88.0 41.2 88.6 41.0 96.4 41.0 C109.3 41.0 108.5 38.2 108.7 80.9 C109.0 114.8 108.9 116.7 107.0 119.8 C105.0 123.0 105.0 123.0 96.7 123.0 C89.4 123.0 88.1 122.7 86.4 120.9 Z M190.4 120.9 C188.6 118.9 188.5 116.5 188.5 64.8 L188.5 10.8 191.3 8.4 C193.7 6.4 195.2 6.0 200.9 6.0 C206.2 6.0 208.3 6.4 210.1 7.9 C212.5 9.8 212.5 10.2 212.8 29.3 L213.1 48.8 219.1 44.7 L225.2 40.5 235.3 40.5 C247.2 40.5 251.0 42.0 257.8 49.3 C265.3 57.5 265.4 57.9 265.8 90.2 C266.2 124.7 266.8 123.0 254.2 123.0 C241.9 123.0 242.6 124.5 242.0 95.8 C241.5 73.8 241.3 71.2 239.5 68.1 C235.2 60.8 227.7 58.6 220.9 62.6 C214.1 66.6 213.6 68.8 213.0 95.1 C212.4 124.0 212.9 123.0 200.5 123.0 C193.4 123.0 192.0 122.7 190.4 120.9 Z M482.6 121.2 C481.0 119.3 466.7 81.1 459.4 58.8 L455.6 47.0 457.6 44.3 C459.6 41.6 460.2 41.5 468.8 41.2 C477.4 40.9 478.0 41.0 479.5 43.3 C480.3 44.6 483.8 55.2 487.2 66.8 C490.6 78.5 493.7 88.0 494.0 88.0 C494.3 87.9 497.6 78.4 501.4 66.7 C505.2 55.0 509.2 44.5 510.3 43.2 C512.1 41.3 513.3 41.0 519.5 41.0 C525.2 41.0 527.0 41.4 528.4 42.9 C529.3 43.9 533.4 54.6 537.4 66.6 L544.7 88.5 550.4 70.5 C553.6 60.6 556.6 50.9 557.2 49.0 C559.2 42.2 561.3 41.0 570.6 41.0 C577.9 41.0 579.2 41.3 581.0 43.2 C582.1 44.4 583.0 46.5 583.0 47.8 C583.0 49.9 577.8 64.9 570.0 85.0 C568.4 89.1 564.9 98.5 562.1 105.8 C559.4 113.2 556.4 120.0 555.4 121.1 C553.0 123.8 539.3 123.9 536.1 121.2 C534.2 119.6 528.7 105.9 522.2 86.8 C520.8 82.5 519.4 79.0 519.1 79.0 C518.8 79.0 515.4 87.9 511.5 98.8 C507.4 110.3 503.6 119.4 502.3 120.8 C500.4 122.7 499.1 123.0 492.2 123.0 C485.8 123.0 484.0 122.7 482.6 121.2 Z M592.1 120.4 C590.0 117.8 590.0 116.8 590.0 64.3 L590.0 10.9 592.5 8.5 C594.6 6.3 595.8 6.0 601.9 6.0 C607.8 6.0 609.3 6.4 611.7 8.4 L614.5 10.8 614.8 62.7 C614.9 91.2 614.8 115.5 614.5 116.8 C613.3 121.7 610.6 123.0 602.1 123.0 C594.7 123.0 594.0 122.8 592.1 120.4 Z M91.5 31.5 C84.5 29.0 81.5 22.1 84.1 14.6 C86.7 7.3 95.1 4.0 102.5 7.6 C113.0 12.5 112.2 27.0 101.3 31.6 C97.4 33.3 96.6 33.3 91.5 31.5 Z"/>
      )}
    </svg>
  );
}
