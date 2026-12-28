import { artwork } from "../components/BrandLogo";
import { brand } from "../config/appConfig";
import { date, hour } from "./date";
export async function download(a, c?, items = [], payment?) {
  const { jsPDF } = await import("jspdf"),
    { autoTable } = await import("jspdf-autotable");
  const pdf = new jsPDF(),
    title = c ? "Prescription" : payment ? "Simulated receipt" : "Appointment";
  pdf
    .setFillColor(7, 61, 53)
    .rect(0, 0, 210, 38, "F")
    .setTextColor(255)
    .setFontSize(20)
    .setProperties({
      title: brand.name + " - " + title,
      author: brand.hospital,
    })
    .setFontSize(10)
    .text(brand.hospital + "   /   Demonstration only", 15, 27)
    .text(
      title +
        "   " +
        (c ? "RX-" + c.id : payment ? "PAY-" + payment.id : a.ref),
      135,
      17,
    );
  try {
    await artwork.decode();
    const width = Math.min(
      55,
      (16 * artwork.naturalWidth) / artwork.naturalHeight,
    );
    pdf.addImage(
      artwork,
      13,
      5,
      width,
      (width * artwork.naturalHeight) / artwork.naturalWidth,
    );
  } catch {
    pdf.setFontSize(20).text(brand.name, 15, 17);
  }
  autoTable(pdf, {
    startY: 47,
    theme: "striped",
    body: [
      ["Visit", a.ref + "   " + date(a.starts) + "   " + hour(a.starts)],
      ["Patient", a.patient_name + "   " + (a.dob || "")],
      ["Clinician", a.clinician + "   " + a.department_name],
      ["Service", a.treatment_name],
      ["Status", a.status],
      ...(payment
        ? [
            [
              "Paid",
              "INR " +
                payment.amount +
                "   " +
                payment.method +
                "   " +
                date(payment.paid_at),
            ],
          ]
        : []),
      ...(c
        ? [
            ["Symptoms", c.symptoms],
            ["Diagnosis", c.diagnosis],
            ["Notes", c.notes],
            ["Advice", c.advice],
            ["Follow-up", c.follow_up || "None"],
          ]
        : []),
    ],
  });
  if (c)
    autoTable(pdf, {
      headStyles: { fillColor: [8, 127, 114] },
      head: [["Medicine", "Dose", "Frequency", "Duration", "Instructions"]],
      body: items.map((m: any) => [
        m.name,
        m.dosage,
        m.frequency,
        m.duration,
        m.instructions,
      ]),
    });
  pdf.save(title + "-" + a.ref + ".pdf");
}
