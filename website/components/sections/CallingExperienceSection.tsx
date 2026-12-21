"use client";

import Image from "next/image";
import { useEffect, useRef, useState } from "react";
import { PauseIcon, PlayIcon } from "@/components/icons/LineSignatureIcons";
import { LINE_RELEASE } from "@/lib/release";

export function CallingExperienceSection() {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const [nearViewport, setNearViewport] = useState(false);
  const [userPaused, setUserPaused] = useState(false);
  const [playing, setPlaying] = useState(false);
  const [allowMotionVideo, setAllowMotionVideo] = useState(true);

  useEffect(() => {
    const prefersReduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    const connection = (navigator as Navigator & { connection?: { saveData?: boolean } })
      .connection;
    if (prefersReduced || connection?.saveData) {
      setAllowMotionVideo(false);
    }
  }, []);

  useEffect(() => {
    const node = containerRef.current;
    if (!node || !allowMotionVideo) return;

    const io = new IntersectionObserver(
      (entries) => {
        const entry = entries[0];
        if (!entry) return;
        if (entry.isIntersecting) {
          setNearViewport(true);
          const video = videoRef.current;
          if (video && !userPaused) {
            video
              .play()
              .then(() => setPlaying(true))
              .catch(() => setPlaying(false));
          }
        } else {
          videoRef.current?.pause();
          setPlaying(false);
        }
      },
      { threshold: 0.25 },
    );
    io.observe(node);

    const onVisibility = () => {
      const video = videoRef.current;
      if (!video) return;
      if (document.hidden) {
        video.pause();
        setPlaying(false);
      } else if (nearViewport && !userPaused) {
        video
          .play()
          .then(() => setPlaying(true))
          .catch(() => setPlaying(false));
      }
    };
    document.addEventListener("visibilitychange", onVisibility);

    return () => {
      io.disconnect();
      document.removeEventListener("visibilitychange", onVisibility);
    };
  }, [allowMotionVideo, nearViewport, userPaused]);

  const togglePlayback = () => {
    const video = videoRef.current;
    if (!video) return;
    if (video.paused) {
      setUserPaused(false);
      video
        .play()
        .then(() => setPlaying(true))
        .catch(() => setPlaying(false));
    } else {
      setUserPaused(true);
      video.pause();
      setPlaying(false);
    }
  };

  return (
    <section
      id="calling"
      aria-labelledby="calling-heading"
      className="border-b border-white/[0.08] bg-[#141019] py-20 sm:py-28"
    >
      <div className="mx-auto grid max-w-6xl items-center gap-12 px-5 sm:px-8 lg:grid-cols-[0.9fr_1.1fr] lg:gap-16">
        <div ref={containerRef} className="relative order-2 mx-auto w-[248px] sm:w-[276px] lg:order-1">
          <div className="device-frame overflow-hidden">
            {allowMotionVideo ? (
              <video
                ref={videoRef}
                className="aspect-[9/20] h-auto w-full object-cover"
                poster={`/assets/screenshots/dialpad-t9.webp?v=${LINE_RELEASE.version}`}
                muted
                playsInline
                loop
                preload={nearViewport ? "metadata" : "none"}
                onPlay={() => setPlaying(true)}
                onPause={() => setPlaying(false)}
              >
                {nearViewport && (
                  <source src="/assets/media/calling-flow.mp4" type="video/mp4" />
                )}
              </video>
            ) : (
              <Image
                src={`/assets/screenshots/dialpad-t9.webp?v=${LINE_RELEASE.version}`}
                alt="Line dialpad T9 matching a contact before placing a native call"
                width={540}
                height={1200}
                loading="lazy"
                className="aspect-[9/20] h-auto w-full object-cover"
              />
            )}
          </div>

          {allowMotionVideo && (
            <button
              type="button"
              onClick={togglePlayback}
              aria-label={playing ? "Pause calling flow recording" : "Play calling flow recording"}
              aria-pressed={!playing}
              className="btn-tactile-icon absolute bottom-4 right-4 inline-flex h-11 w-11 cursor-pointer items-center justify-center rounded-full border border-white/15 bg-[#141019]/88 text-[#F7EFF6] backdrop-blur-sm hover:border-[#FFD29C]/45 hover:bg-[#271F2E]"
            >
              {playing ? (
                <PauseIcon className="h-4 w-4" />
              ) : (
                <PlayIcon className="h-4 w-4" />
              )}
            </button>
          )}
        </div>

        <div className="order-1 lg:order-2">
          <h2
            id="calling-heading"
            className="text-balance text-[clamp(1.875rem,3.2vw,2.75rem)] font-semibold leading-[1.08] tracking-[-0.03em] text-[#F7EFF6]"
          >
            From dialpad tap to live call without clutter.
          </h2>
          <p className="mt-5 max-w-[46ch] text-pretty text-base text-[#B8A5B8]">
            Native Android Telecom state keeps connecting timers accurate, delegates proximity wake-lock handling to InCallService, and keeps audio route switches steady.
          </p>

          <dl className="mt-9 grid gap-6 border-t border-white/[0.09] pt-6 sm:grid-cols-2">
            <div>
              <dt className="text-base font-semibold text-[#F7EFF6]">
                Lock-screen safe intake
              </dt>
              <dd className="mt-1.5 text-sm leading-relaxed text-[#B8A5B8]">
                Press and hold to answer or decline while locked, with optional one-tap Simple Mode controls.
              </dd>
            </div>
            <div>
              <dt className="text-base font-semibold text-[#F7EFF6]">
                Steady audio routing
              </dt>
              <dd className="mt-1.5 text-sm leading-relaxed text-[#B8A5B8]">
                Switch between earpiece, speaker, wired headset, and Bluetooth without dropping state or shifting controls.
              </dd>
            </div>
          </dl>
        </div>
      </div>
    </section>
  );
}
