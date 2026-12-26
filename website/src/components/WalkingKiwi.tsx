import { type ReactNode, useEffect, useRef } from 'react';

// Units are those of the banner, static/img/banner.svg.
const WATER = 273;
const CENTER = 1039;
const REACH = 55;
const STRIDE = 18;
const LAP = 11;
const HIPS = [190, 262];
const RINGS = 36;
const LIFE = 4.2;

type Ripple = { x: number; born: number; strength: number };

const smooth = (p: number) => p * p * (3 - 2 * p);
const clamp = (p: number) => Math.min(1, Math.max(0, p));

/** Where the bird is at [time]: right for 4.2s, a rest, back again, another rest. */
function pose(time: number) {
  const lap = Math.floor(time / LAP);
  const t = time - lap * LAP;
  const there = clamp(t / 4.2);
  const back = clamp((t - 5.5) / 4.2);
  const x = -REACH + 2 * REACH * (smooth(there) - smooth(back));
  const walked = 2 * REACH * (2 * lap + smooth(there) + smooth(back));
  const moving = t < 4.2 ? there : t >= 5.5 && t < 9.7 ? back : 0;
  // It turns around halfway through each rest.
  const turn = (at: number) => smooth(clamp((t - at) / 0.3));
  const face = Math.cos(Math.PI * (turn(4.7) + turn(10.2)));
  return { x, walked, face, effort: Math.min(1, 6 * moving * (1 - moving)) };
}

export default function WalkingKiwi({ className }: { className?: string }): ReactNode {
  const svg = useRef<SVGSVGElement>(null);

  useEffect(() => {
    const root = svg.current;
    if (!root || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return undefined;

    const bird = root.querySelector('[data-bird]') as SVGGElement;
    const body = root.querySelector('[data-body]') as SVGGElement;
    const legs = root.querySelectorAll<SVGPathElement>('[data-leg]');
    const rings = root.querySelectorAll<SVGEllipseElement>('[data-ring]');
    root.querySelector('[data-still]')?.setAttribute('display', 'none');

    let ripples: Ripple[] = [];
    let steps = 0;
    let nextIdle = 0;
    let frame = 0;
    let start: number | undefined;

    // One disturbance sends out a short train of waves, each weaker than the one before.
    const splash = (x: number, time: number, strength: number, waves: number) => {
      for (let i = 0; i < waves; i += 1) ripples.push({ x, born: time + i * 0.36, strength: strength * 0.55 ** i });
    };

    const draw = (now: number) => {
      start ??= now;
      const time = (now - start) / 1000;
      const { x, walked, face, effort } = pose(time);
      const phase = (walked / STRIDE) * Math.PI;
      const swing = Math.sin(phase) * 22 * effort;
      const bob = -Math.abs(Math.sin(phase)) * 6 * effort;

      bird.setAttribute('transform', `translate(${CENTER + x} 0) scale(${face || 0.001} 1) translate(${-CENTER} 0)`);
      body.setAttribute('transform', `translate(0 ${bob}) rotate(${Math.sin(phase) * 2 * effort} 214 366)`);
      legs.forEach((leg, i) => leg.setAttribute('transform', `rotate(${i ? -swing : swing} ${HIPS[i]} 366)`));

      const foot = (local: number) => CENTER + x + face * (880 + 0.6 * local - CENTER);
      const step = Math.floor(walked / STRIDE);
      if (step !== steps) {
        steps = step;
        splash(foot(HIPS[step % 2] + 13), time, 0.7, 2);
        nextIdle = time + 1;
      } else if (time >= nextIdle) {
        splash(foot(239), time, 0.6, 3);
        nextIdle = time + 1.8;
      }

      ripples = ripples.filter((ripple) => time - ripple.born < LIFE).slice(-RINGS);
      rings.forEach((ring, i) => {
        const ripple = ripples[i];
        const age = ripple ? (time - ripple.born) / LIFE : -1;
        if (age < 0) {
          ring.setAttribute('opacity', '0');
          return;
        }
        // Fast at first, slower and fainter as the same energy covers a longer circle.
        const radius = 16 + 330 * age ** 0.72;
        ring.setAttribute('cx', String(ripple.x));
        ring.setAttribute('rx', String(radius));
        ring.setAttribute('ry', String(radius * 0.22));
        ring.setAttribute('opacity', String(ripple.strength * (1 - age) ** 1.7 * Math.min(1, age * 14)));
        ring.setAttribute('stroke-width', String(1 + 4 * ripple.strength * (1 - age)));
      });
      frame = requestAnimationFrame(draw);
    };

    frame = requestAnimationFrame(draw);
    return () => cancelAnimationFrame(frame);
  }, []);

  return (
    <svg ref={svg} className={className} viewBox="855 90 350 232" aria-hidden="true">
      <g fill="none" stroke="#9bd33f">
        {Array.from({ length: RINGS }, (_, i) => (
          <ellipse key={i} data-ring cx={CENTER} cy={WATER} rx="0" ry="0" opacity="0" />
        ))}
        {/* What shows without motion. */}
        <g data-still strokeWidth="3">
          {[[78, 14, 0.8], [130, 28, 0.45], [210, 46, 0.25], [310, 68, 0.12]].map(([rx, ry, opacity]) => (
            <ellipse key={rx} cx="1023" cy={WATER} rx={rx} ry={ry} opacity={opacity} />
          ))}
        </g>
      </g>
      <g data-bird>
        <g transform="matrix(.6 0 0 .6 880 25)">
          {HIPS.map((hip) => (
            <path key={hip} data-leg d={`M${hip} 366v44h26`} fill="none" stroke="#e8b45a" strokeLinecap="round" strokeLinejoin="round" strokeWidth="14" />
          ))}
          <g data-body>
            <ellipse cx="214" cy="270" fill="#8b6534" rx="132" ry="112" />
            <circle cx="306" cy="208" r="70" fill="#8b6534" />
            <path fill="#e8b45a" d="M362 200c48 14 78 70 86 154-28-64-54-104-98-114Z" />
            <circle cx="326" cy="192" r="12" fill="#111" />
            <circle cx="330" cy="188" r="4" fill="#fff" />
            <path fill="none" stroke="#a98248" strokeLinecap="round" strokeWidth="11" d="M140 256q50-22 104 0m-116 40q62-24 130 0" />
          </g>
        </g>
      </g>
    </svg>
  );
}
