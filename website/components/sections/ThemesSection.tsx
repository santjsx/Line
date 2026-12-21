"use client";

import Image from "next/image";
import { useState } from "react";

const themes = [
  ["vice-city", "GTA VI", "#67324e", "#eb85b8", "#ffd29c"],
  ["oled-gradient", "OLED – Gradient", "#807aff", "#ff71b6", "#ffac73"],
  ["arctic-glow", "Arctic Glow", "#155be8", "#65cfff", "#9ccbff"],
  ["cherry-mist", "Cherry Mist", "#ce2259", "#ff719b", "#faa4c7"],
  ["sunset-core", "Sunset Core", "#d44713", "#ff8744", "#ff9b57"],
  ["violet-haze", "Violet Haze", "#6432d7", "#b794ff", "#ddc7ff"],
  ["midnight-shift", "Midnight Shift", "#0b0f24", "#798eff", "#b9c8ff"],
];

const shapes = [
  ["system-default", "System default"],
  ["circle", "Circle"],
  ["rounded-square", "Rounded square"],
  ["squircle", "Squircle"],
  ["teardrop", "Teardrop"],
  ["hexagon", "Hexagon"],
  ["rounded-hexagon", "Rounded hexagon"],
];

export function ThemesSection() {
  const [theme, setTheme] = useState(themes[1]);
  const [shape, setShape] = useState(shapes[4]);
  const [id, name, , accent, highlight] = theme;
  const icon = (key: string) => `/assets/themes/${id}-${key}.webp`;

  return (
    <section id="themes" aria-labelledby="themes-title" className="overflow-hidden border-b border-white/[0.08]">
      <div className="mx-auto grid max-w-6xl items-center gap-10 px-5 py-16 sm:px-8 md:grid-cols-[1.15fr_1fr] md:py-24">
        <div className="relative z-10 mx-auto w-full max-w-lg md:mx-0">
          <h2 id="themes-title" className="text-[clamp(2rem,4vw,3.4rem)] font-semibold leading-[1.1] tracking-[-0.04em]">
            Seven themes.
            <span className="font-editorial block font-normal" style={{ color: highlight }}>Seven icon shapes.</span>
          </h2>
          <p className="mt-5 max-w-[44ch] text-pretty text-[#B8A5B8]">
            Try a theme on Recents, then pick a shape for your home screen. Line keeps your shape when you switch themes.
          </p>
          {[
            { label: "Theme", options: themes, value: theme, select: setTheme },
            { label: "App icon shape", options: shapes, value: shape, select: setShape },
          ].map(({ label, options, value, select }) => (
            <fieldset key={label} className="mt-7 min-w-0">
              <legend className="flex w-full justify-between gap-2 text-sm font-semibold">
                {label}<span style={{ color: highlight }}>{value[1]}</span>
              </legend>
              <div className="mt-3 grid grid-cols-7 gap-1 sm:gap-2">
                {options.map((option) => {
                  const [key, title, start, mid, end] = option;
                  return (
                    <label key={key} title={title} className="relative grid min-h-11 cursor-pointer place-items-center">
                      <input
                        className="peer sr-only"
                        type="radio"
                        name={label}
                        value={key}
                        aria-label={title}
                        checked={value === option}
                        onChange={() => select(option)}
                      />
                      <span
                        className="grid aspect-square w-full max-w-16 place-items-center rounded-[26%] border-2 border-transparent p-[6%] transition-colors hover:bg-white/10 peer-focus-visible:outline-2 peer-focus-visible:outline-offset-2 peer-focus-visible:outline-white"
                        style={value === option ? { borderColor: accent } : undefined}
                      >
                        {start ? (
                          <span className="aspect-square w-[84%] rounded-full ring-1 ring-inset ring-white/15"
                            style={{ background: `linear-gradient(135deg, ${start}, ${mid} 60%, ${end})` }} />
                        ) : (
                          <Image src={icon(key)} alt="" width={192} height={192} className="w-full" />
                        )}
                      </span>
                    </label>
                  );
                })}
              </div>
            </fieldset>
          ))}
          <p className="mt-6 text-sm text-[#B8A5B8]">
            Find both options in Settings. Your launcher may adjust the icon’s outer edge.
          </p>
        </div>
        <figure className="relative isolate mx-auto w-[min(64vw,254px)]">
          <div aria-hidden="true" className="absolute -inset-x-[75%] -inset-y-[10%] -z-10"
            style={{ background: `radial-gradient(ellipse, ${accent}4d, transparent 69%)` }} />
          <Image src={`/assets/themes/${id}.webp`} width={540} height={1200}
            className="device-frame h-auto w-full" alt={`Recents in Line with the ${name} theme`} />
          <Image src={icon(shape[0])} width={192} height={192}
            className="absolute -right-[17%] bottom-[17%] w-[48%] drop-shadow-2xl"
            alt={`${name} app icon, ${shape[1]}`} />
        </figure>
      </div>
    </section>
  );
}
