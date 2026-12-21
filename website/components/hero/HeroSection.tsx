import Image from "next/image";
import { DownloadIcon } from "@/components/icons/LineSignatureIcons";
import { LINE_RELEASE } from "@/lib/release";

/**
 * Centered editorial hero bleeding to y = 0 behind the transparent header.
 * Zero 50/50 split, zero spec strip, zero JS-gated opacity:0 text.
 */
export function HeroSection() {
  return (
    <section
      id="top"
      aria-labelledby="hero-title"
      className="vice-hero-wash relative overflow-hidden border-b border-white/[0.08]"
    >
      <div className="mx-auto flex max-w-6xl flex-col items-center px-5 pb-12 pt-24 text-center sm:px-8 sm:pb-16 sm:pt-28">
        <h1
          id="hero-title"
          className="hero-enter-title font-editorial max-w-4xl text-balance text-[clamp(2.9rem,7vw,5.4rem)] font-normal leading-[0.94] tracking-[-0.035em] text-[#F7EFF6]"
        >
          Make every call personal.
        </h1>

        <p className="hero-enter-copy mt-5 max-w-[42ch] text-pretty text-base leading-relaxed text-[#B8A5B8]">
          A native Android dialer with custom contact posters, steady T9 dialing, and safe call controls.
        </p>

        <div className="hero-enter-action mt-7 flex flex-col items-center gap-3">
          <a
            href={LINE_RELEASE.apkDownloadUrl}
            className="btn-tactile inline-flex min-h-12 items-center gap-2.5 rounded-full bg-[#F7EFF6] px-7 text-base font-semibold text-[#141019] hover:bg-[#FFD29C]"
          >
            <DownloadIcon className="h-[18px] w-[18px]" />
            <span>Download for Android</span>
          </a>
          <p className="tabular-nums text-sm text-[#9E8DA3]">
            Version {LINE_RELEASE.version} for {LINE_RELEASE.minAndroid} and newer ({LINE_RELEASE.apkSizeLabel})
          </p>
        </div>

        <figure className="hero-enter-stage mt-9 w-[244px] sm:mt-11 sm:w-[272px]">
          <div className="device-frame overflow-hidden">
            <Image
              src={`/assets/screenshots/poster-calling.webp?v=${LINE_RELEASE.version}`}
              alt="Line active call screen showing Aarav Sharma contact poster with adaptive dark controls"
              width={540}
              height={1200}
              priority
              className="aspect-[9/20] h-auto w-full object-cover"
            />
          </div>
        </figure>
      </div>
    </section>
  );
}
