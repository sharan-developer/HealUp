import { useState, useEffect } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import {
  Eye,
  EyeOff,
  Mail,
  LockKeyhole,
  ArrowRight,
  ShieldCheck,
  UserRound,
  Stethoscope,
} from "lucide-react";
import { motion, AnimatePresence } from "framer-motion";
import { brand } from "../../config/appConfig";
import BrandLogo from "../../components/BrandLogo";
import { Button } from "../../components/Common";
import { api, problem } from "../../services/api";
const portals = [
  { path: "patient", label: "Patient", role: "PATIENT", icon: UserRound },
  { path: "doctor", label: "Doctor", role: "DOCTOR", icon: Stethoscope },
  { path: "admin", label: "Admin", role: "SUPER_ADMIN", icon: ShieldCheck },
];
const login = z.object({
  email: z.email("Enter a valid email address"),
  password: z.string().min(8, "Use at least 8 characters").max(64),
});
const join = login
  .extend({
    name: z.string().trim().min(2),
    phone: z.string().regex(/^\+?[0-9]{7,15}$/, "Enter 7–15 digits"),
    dob: z
      .string()
      .refine((s) => Date.parse(s) < Date.now(), "Enter your birth date"),
    confirm: z.string(),
  })
  .refine((f) => f.password === f.confirm, {
    path: ["confirm"],
    message: "Passwords must match",
  });
export default function Auth({ ready }) {
  const location = useLocation();
  const portal =
    portals.find((p) => p.path === location.pathname.split("/")[1]) ??
    portals[0];
  return <PortalLogin key={portal.role} portal={portal} ready={ready} />;
}

function PortalLogin({
  ready,
  portal,
}: {
  ready: () => void;
  portal: (typeof portals)[number];
}) {
  const navigate = useNavigate();
  const [signup, toggle] = useState(false),
    [visible, show] = useState(false),
    [error, set] = useState(""),
    [slide, next] = useState(0);
  useEffect(() => {
    document.title =
      (signup ? "Patient registration" : portal.label + " login") +
      " | " +
      brand.name;
  }, [portal, signup]);
  useEffect(() => {
    let t = setInterval(() => next((i) => (i + 1) % brand.photos.length), 9500);
    return () => clearInterval(t);
  }, []);
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<any>({ resolver: zodResolver(signup ? join : login) });
  const autocomplete: Record<string, string> = {
    name: "name",
    email: signup ? "email" : "username",
    phone: "tel",
    dob: "bday",
    password: signup ? "new-password" : "current-password",
    confirm: "new-password",
  };
  function field(key, label, type = "text", Icon?: any) {
    return (
      <label htmlFor={key}>
        {label}
        <div className="control">
          {Icon && <Icon />}
          <input
            id={key}
            aria-invalid={!!errors[key]}
            aria-describedby={errors[key] ? key + "-error" : undefined}
            autoComplete={autocomplete[key]}
            placeholder={
              key === "email"
                ? "you@example.com"
                : type === "password"
                  ? "••••••••"
                  : label
            }
            type={type === "password" && visible ? "text" : type}
            {...register(key)}
          />
          {key === "password" && (
            <button
              aria-label={visible ? "Hide password" : "Show password"}
              aria-controls="password"
              type="button"
              className="link"
              onClick={() => show(!visible)}
            >
              {visible ? <EyeOff /> : <Eye />}
            </button>
          )}
        </div>
        {errors[key] && <em id={key + "-error"}>{String(errors[key]?.message)}</em>}
      </label>
    );
  }
  return (
    <main className="auth">
      <aside>
        <AnimatePresence>
          {
            <motion.div
              key={slide}
              className="scene"
              style={{ backgroundImage: "url(" + brand.photos[slide] + ")" }}
              initial={{ opacity: 0, scale: 1 }}
              animate={{ opacity: 1, scale: 1.06 }}
              exit={{ opacity: 0 }}
              transition={{
                opacity: { duration: 1.4 },
                scale: { duration: 11 },
              }}
            />
          }
        </AnimatePresence>
        <BrandLogo />
        <div className="story">
          <small>01 &nbsp; / &nbsp; INTEGRATED HEALTHCARE</small>
          <h1>
            {brand.tagline.split(" ")[0]}
            <br />
            <i>{brand.tagline.split(" ").slice(1).join(" ")}</i>
          </h1>
          <p>
            One place for patients, doctors and hospital teams to stay
            connected.
          </p>
          <svg viewBox="0 0 470 60">
            <motion.path
              d="M0 32H84l9 -7 9 7h10l9 -30 13 55 11 -36 9 11h17q12 -16 22 0H470"
              fill="none"
              stroke="currentColor"
              initial={{ pathLength: 0 }}
              animate={{ pathLength: 1 }}
              transition={{ duration: 2 }}
            />
          </svg>
        </div>
        <div className="row">
          {brand.photos.map((_, i) => (
            <button
              key={i}
              aria-label={"Photo " + (i + 1)}
              className={slide === i ? "selected" : ""}
              onClick={() => next(i)}
            />
          ))}
        </div>
      </aside>
      <article>
        <BrandLogo />
        <motion.form
          key={String(signup)}
          initial={{ opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          noValidate
          onSubmit={handleSubmit(async (f) => {
            try {
              if (signup) await api.post("/auth/register", f);
              else await api.post("/auth/login", { ...f, portal: portal.role });
              ready();
            } catch (e) {
              set(problem(e));
            }
          })}
        >
          <small className="eyebrow">Secure portal</small>
          <h1>{signup ? "Create account" : portal.label + " login"}</h1>
          {signup ? (
            <p>Register as a patient to begin.</p>
          ) : (
            <div
              className="portal-options"
              role="group"
              aria-label="Choose your portal"
            >
              {portals.map(({ path, label, icon: Icon }) => (
                <button
                  type="button"
                  key={path}
                  aria-pressed={path === portal.path}
                  disabled={isSubmitting}
                  onClick={() => navigate("/" + path + "/login")}
                >
                  <Icon aria-hidden="true" />
                  {label}
                </button>
              ))}
            </div>
          )}
          {signup && (
            <>
              {field("name", "Full name")}
              <div className="grid2">
                {field("phone", "Phone", "tel")}
                {field("dob", "Date of birth", "date")}
              </div>
            </>
          )}
          {field("email", "Email address", "email", Mail)}
          {field("password", "Password", "password", LockKeyhole)}
          {signup && field("confirm", "Confirm password", "password")}
          {error && <em role="alert">{error}</em>}
          <Button disabled={isSubmitting}>
            {signup ? "Create account" : "Sign in"}
            <ArrowRight />
          </Button>
          {portal.role === "PATIENT" ? (
            <center>
              {signup ? "Already registered?" : "New patient?"}{" "}
              <button
                type="button"
                className="link"
                disabled={isSubmitting}
                onClick={() => {
                  reset();
                  show(false);
                  set("");
                  toggle(!signup);
                }}
              >
                {signup ? "Sign in" : "Create an account"}
              </button>
            </center>
          ) : (
            <center>
              Use your hospital-issued {portal.label.toLowerCase()} account.
            </center>
          )}
        </motion.form>
        <footer>
          <ShieldCheck /> Demonstration only · Use fictional data
        </footer>
      </article>
    </main>
  );
}
