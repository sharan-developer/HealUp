import { motion } from "framer-motion";
import { X, ArrowRight, Inbox } from "lucide-react";

import { usePortal } from "../context/Portal";
import { useState } from "react";
export function Button({ children, ...props }: any) {
  return (
    <motion.button whileTap={{ scale: 0.97 }} {...props}>
      {children}
    </motion.button>
  );
}
export function Photo({ doc }: any) {
  const [bad, set] = useState(false);
  return doc?.photo && !bad ? (
    <img
      className="photo"
      src={"/" + doc.photo + ".jpg"}
      onError={() => set(true)}
      alt={doc.name}
    />
  ) : (
    <span className="photo">
      {doc?.name
        ?.split(" ")
        .slice(-2)
        .map((s) => s[0])
        .join("")}
    </span>
  );
}
export function Empty({ children = "Nothing here yet" }: any) {
  return (
    <p className="empty">
      <Inbox />
      {children}
    </p>
  );
}
export function Panel({ title, link, children, action }: any) {
  const { go } = usePortal();
  return (
    <section>
      <div className="row spread">
        <h3>{title}</h3>
        {link && (
          <button className="link" onClick={() => go(link)}>
            View all <ArrowRight />
          </button>
        )}
        {action}
      </div>
      {children}
    </section>
  );
}
export function Modal({ title, close, children }: any) {
  return (
    <div className="veil" onMouseDown={close}>
      <motion.section
        role="dialog"
        aria-modal
        initial={{ opacity: 0, y: 18 }}
        animate={{ opacity: 1, y: 0 }}
        onMouseDown={(e) => e.stopPropagation()}
      >
        <div className="row spread">
          <h2>{title}</h2>
          <button className="ghost" onClick={close} aria-label="Close">
            <X />
          </button>
        </div>
        {children}
      </motion.section>
    </div>
  );
}
export function Field({ label, ...props }: any) {
  return (
    <label>
      {label}
      <input required {...props} />
    </label>
  );
}
export function Select({ label, items, empty = "All", ...props }: any) {
  return (
    <label>
      {label}
      <select {...props}>
        {empty && <option value="">{empty}</option>}
        {items.map((i) => (
          <option key={i.id ?? i} value={i.id ?? i}>
            {i.name ?? i}
          </option>
        ))}
      </select>
    </label>
  );
}
export const values = (e) => {
  e.preventDefault();
  return Object.fromEntries(new FormData(e.currentTarget));
};
export const Tag = ({ children }: any) => (
  <span className={"tag " + children}>
    {String(children).replaceAll("_", " ").toLowerCase()}
  </span>
);
export function Stats({ items }: any) {
  return (
    <div className="stats">
      {Object.entries(items).map(([title, value]) => (
        <div key={title}>
          <small>{title}</small>
          <b>{String(value)}</b>
        </div>
      ))}
    </div>
  );
}
