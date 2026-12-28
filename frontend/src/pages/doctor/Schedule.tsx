import { useState } from "react";
import { usePortal } from "../../context/Portal";
import { Field, Panel, values } from "../../components/Common";
export function Schedule({ doctor, readonly = false }) {
  const { d, save } = usePortal();
  const [week, set] = useState(() =>
    [
      "Monday",
      "Tuesday",
      "Wednesday",
      "Thursday",
      "Friday",
      "Saturday",
      "Sunday",
    ].map((name, i) => {
      const s = d.schedules.find(
        (x) => x.doctor === doctor && x.weekday === i + 1,
      );
      return {
        name,
        on: !!s,
        start: s?.start_time || "09:00",
        end: s?.end_time || "18:00",
        minutes: s?.minutes || 30,
        breaks: d.blocks
          .filter((b) => b.schedule_id === s?.id)
          .map((b) => ({ start: b.start_time, end: b.end_time })),
      };
    }),
  );
  function update(i, change) {
    set(week.map((s, j) => (i === j ? { ...s, ...change } : s)));
  }
  return (
    <Panel title="Weekly working hours">
      <p>
        Existing visits stay confirmed. Block lunch or any unavailable period
        inside a shift.
      </p>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          save(
            "/schedules",
            week.flatMap((s, i) =>
              s.on
                ? [
                    {
                      weekday: i + 1,
                      start: s.start,
                      end: s.end,
                      minutes: s.minutes,
                      breaks: s.breaks,
                    },
                  ]
                : [],
            ),
            "put",
          );
        }}
      >
        {week.map((s, i) => (
          <fieldset disabled={readonly} key={i}>
            <label className="row">
              <input
                type="checkbox"
                checked={s.on}
                onChange={() => update(i, { on: !s.on })}
              />
              {s.name}
            </label>
            {s.on && (
              <>
                <div className="filters">
                  {["start", "end", "minutes"].map((k) => (
                    <Field
                      key={k}
                      label={k}
                      type={k === "minutes" ? "number" : "time"}
                      value={s[k]}
                      onChange={(e) => update(i, { [k]: e.target.value })}
                    />
                  ))}
                  {!readonly && (
                    <button
                      type="button"
                      className="outline"
                      onClick={() =>
                        update(i, {
                          breaks: [
                            ...s.breaks,
                            { start: "13:00", end: "14:00" },
                          ],
                        })
                      }
                    >
                      Block time
                    </button>
                  )}
                </div>
                {s.breaks.map((b, j) => (
                  <div key={j} className="filters">
                    {["start", "end"].map((k) => (
                      <Field
                        key={k}
                        label={"Block " + k}
                        type="time"
                        value={b[k]}
                        onChange={(e) =>
                          update(i, {
                            breaks: s.breaks.map((x, l) =>
                              l === j ? { ...x, [k]: e.target.value } : x,
                            ),
                          })
                        }
                      />
                    ))}
                    {!readonly && (
                      <button
                        type="button"
                        className="link"
                        onClick={() =>
                          update(i, {
                            breaks: s.breaks.filter((_, k) => k !== j),
                          })
                        }
                      >
                        Remove
                      </button>
                    )}
                  </div>
                ))}
              </>
            )}
          </fieldset>
        ))}
        {!readonly && <button>Save weekly schedule</button>}
      </form>
    </Panel>
  );
}
