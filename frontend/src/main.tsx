import { createRoot } from "react-dom/client";
import { useState, lazy, Suspense } from "react";
import { BrowserRouter } from "react-router-dom";
import { MotionConfig } from "framer-motion";
import {
  QueryClient,
  QueryClientProvider,
  useQuery,
} from "@tanstack/react-query";
import { BrandLoading } from "./components/BrandLogo";
import Auth from "./pages/auth/Auth";
const Shell = lazy(() => import("./layouts/Shell"));
import { get, api } from "./services/api";
import { theme } from "./config/theme";
import { brand } from "./config/appConfig";
import "@fontsource-variable/manrope";
import "@fontsource-variable/playfair-display";
import "./styles/theme.css";
const client = new QueryClient({
  defaultOptions: { queries: { retry: false } },
});
for (const [k, v] of Object.entries(theme))
  document.documentElement.style.setProperty("--" + k, v);
document.title = brand.name + " · " + brand.tagline;
function App() {
  const [dark, set] = useState(false);
  const session = useQuery({
    queryKey: ["session"],
    queryFn: () => get("/dashboard"),
    refetchInterval: (q) => (q.state.data ? 12000 : false),
  });
  const clear = () => {
    client.clear();
    const portal = session.data.me.role.toLowerCase().replace("super_", "");
    window.location.replace("/" + portal + "/login");
  };
  api.defaults.withCredentials = true;
  return (
    <div className={dark ? "dark" : ""}>
      {session.isPending ? (
        <BrandLoading />
      ) : session.isError ? (
        (session.error as any).response?.status === 401 ? (
          <Auth ready={() => session.refetch()} />
        ) : (
          <center>
            {brand.name} temporarily unavailable{" "}
            <button onClick={() => session.refetch()}>Retry</button>
          </center>
        )
      ) : (
        <Suspense fallback={<BrandLoading />}>
          <Shell
            d={session.data}
            logout={async () => {
              await api.post("/auth/logout");
              clear();
            }}
            dark={dark}
            theme={set}
          />
        </Suspense>
      )}
    </div>
  );
}
createRoot(document.getElementById("root")!).render(
  <BrowserRouter>
    <MotionConfig
      reducedMotion="user"
      transition={{ duration: brand.duration }}
    >
      <QueryClientProvider client={client}>
        <App />
      </QueryClientProvider>
    </MotionConfig>
  </BrowserRouter>,
);
