import { useQuery } from "@tanstack/react-query";
import { Panel, Stats } from "../../components/Common";
import { get } from "../../services/api";

type Snapshot = {
  database: string;
  uptimeSeconds: number;
  cpuPercent: number | null;
  heapUsed: number;
  heapMax: number;
  activeConnections: number | null;
  maxConnections: number | null;
  requests: number;
  clientErrors: number;
  serverErrors: number;
  meanMs: number | null;
};

function Meter({ label, value, limit, description }: {
  label: string; value: number | null; limit: number | null; description: string;
}) {
  return (
    <div>
      <div className="row spread">
        <span>{label}</span>
        <strong>{value == null || !limit ? "Unavailable" : description}</strong>
      </div>
      {value != null && limit != null && limit > 0 &&
        <progress aria-label={label} value={value} max={limit}
          style={{ width: "100%", height: 10, accentColor: "var(--action)" }} />}
    </div>
  );
}

function uptime(s: number) {
  if (s < 60) return s + "s";
  if (s < 3600) return Math.floor(s / 60) + "m " + s % 60 + "s";
  return Math.floor(s / 3600) + "h " + Math.floor(s / 60) % 60 + "m";
}

export default function Monitoring() {
  const query = useQuery<Snapshot>({
    queryKey: ["admin", "monitoring"],
    queryFn: () => get("/admin/monitoring"),
    refetchInterval: 15000,
    retry: false,
    gcTime: 0,
  });
  const d = query.data;
  const refresh = <button className="outline" onClick={() => query.refetch()}
    disabled={query.isFetching}>Refresh</button>;
  if (query.isError || !d) return (
    <Panel title="Service health" action={refresh}>
      {query.isError ? <p role="alert">Monitoring unavailable. Check the backend and your session.</p>
        : <p>Checking services…</p>}
    </Panel>
  );
  const errors = d.clientErrors + d.serverErrors;
  const heap = (n: number) => Math.round(n / 1048576);
  return (
    <>
      <Panel title="Service health" action={refresh}>
        <div className="line spread"><strong>Spring Boot API</strong><b>Online</b></div>
        <div className="line spread"><strong>MySQL</strong>
          <b role="status">{d.database === "UP" ? "Connected" : d.database}</b>
        </div>
        <small>Updated {new Date(query.dataUpdatedAt).toLocaleTimeString()} · Refreshes every 15 seconds</small>
      </Panel>
      <Stats items={{
        "Backend uptime": uptime(d.uptimeSeconds),
        "API requests": d.requests.toLocaleString(),
        "Mean response": d.meanMs == null ? "—" : d.meanMs.toFixed(1) + " ms",
        "HTTP errors": errors.toLocaleString(),
      }} />
      <div className="grid2">
        <Panel title="Resource usage">
          <Meter label="Process CPU" value={d.cpuPercent} limit={100}
            description={d.cpuPercent?.toFixed(1) + "%"} />
          <Meter label="JVM heap" value={d.heapUsed} limit={d.heapMax}
            description={heap(d.heapUsed) + " / " + heap(d.heapMax) + " MiB"} />
          <Meter label="Active DB connections" value={d.activeConnections} limit={d.maxConnections}
            description={d.activeConnections + " / " + d.maxConnections} />
        </Panel>
        <Panel title="API responses">
          {[["Other responses", d.requests - errors], ["Client errors (4xx)", d.clientErrors],
            ["Server errors (5xx)", d.serverErrors]].map(([label, count]) =>
            <div key={label} className="line spread"><span>{label}</span><b>{count.toLocaleString()}</b></div>)}
          <small>Completed API requests since startup, excluding monitoring checks.</small>
        </Panel>
      </div>
    </>
  );
}
