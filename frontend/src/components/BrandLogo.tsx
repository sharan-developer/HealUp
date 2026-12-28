import { motion, useReducedMotion } from "framer-motion";
import { useEffect, useState } from "react";
import { brand } from "../config/appConfig";

// Use the original bitmap for every surface. Crop only the compact presentation.
export const artwork = new Image();
artwork.src = brand.logo;
const emblem = artwork
  .decode()
  .then(() => {
    const canvas = document.createElement("canvas");
    const { x, y, size } = brand.emblem;
    const w = artwork.naturalWidth,
      h = artwork.naturalHeight;
    const side = Math.round(size * h);
    canvas.width = canvas.height = side;
    const ctx = canvas.getContext("2d")!;
    ctx.drawImage(
      artwork,
      Math.round(x * w),
      Math.round(y * h),
      side,
      side,
      0,
      0,
      side,
      side,
    );
    const url = canvas.toDataURL();
    const icon =
      document.querySelector<HTMLLinkElement>('link[rel="icon"]') ??
      document.createElement("link");
    icon.rel = "icon";
    icon.type = "image/png";
    icon.href = url;
    document.head.appendChild(icon);
    return url;
  })
  .catch(() => "");

export default function BrandLogo({ compact = false }: { compact?: boolean }) {
  const [mark, setMark] = useState("");
  const [failed, setFailed] = useState(false);
  const reduced = useReducedMotion();
  useEffect(() => {
    if (compact) void emblem.then(setMark);
  }, [compact]);
  const src = compact ? mark : brand.logo;
  return (
    <motion.div
      className={compact ? "logo emblem" : "logo"}
      initial={reduced ? false : { opacity: 0, y: 3 }}
      animate={{ opacity: 1, y: 0 }}
      whileHover={reduced ? undefined : { scale: 1.025 }}
      transition={{ duration: brand.duration }}
    >
      {failed
        ? brand.name
        : src && (
            <img src={src} alt={brand.name} onError={() => setFailed(true)} />
          )}
    </motion.div>
  );
}

export function BrandLoading() {
  return (
    <div
      className="brand-loading"
      role="status"
      aria-label={"Loading " + brand.name}
    >
      <BrandLogo />
      <div className="skeleton" />
    </div>
  );
}
