import { useEffect, useState } from "react";
import { api, USE_MOCK } from "../api/index.js";
import { Button, ErrorBox, Loading, Modal, fmtSize } from "./ui.jsx";

export default function DocumentPreviewModal({ doc, onClose }) {
  const [state, setState] = useState({ loading: true, error: null, url: null, html: null, text: null, kind: "unsupported" });

  useEffect(() => {
    let active = true;
    let objectUrl = null;
    if (!doc?.id || USE_MOCK) {
      setState({ loading: false, error: USE_MOCK ? new Error("File preview requires the Spring Boot backend (VITE_USE_MOCK=false).") : null, url: null, html: null, text: null, kind: "unsupported" });
      return undefined;
    }

    const mime = (doc.content_type || "").toLowerCase();
    const ext = (doc.file_name || "").split(".").pop()?.toLowerCase() || "";
    const isPdf = mime === "application/pdf" || ext === "pdf";
    const isImage = mime.startsWith("image/") || ["png", "jpg", "jpeg", "gif", "webp"].includes(ext);
    const isDocx = mime === "application/vnd.openxmlformats-officedocument.wordprocessingml.document" || ext === "docx";
    const isText = mime === "text/plain" || mime === "text/csv" || ["txt", "csv"].includes(ext);

    (async () => {
      try {
        if (isDocx) {
          const html = await api.fetchDocumentPreviewHtml(doc.id);
          if (active) setState({ loading: false, error: null, url: null, html, text: null, kind: "docx" });
        } else if (isPdf || isImage) {
          const { blob } = await api.fetchDocumentPreviewBlob(doc.id);
          objectUrl = URL.createObjectURL(blob);
          if (active) setState({ loading: false, error: null, url: objectUrl, html: null, text: null, kind: isPdf ? "pdf" : "image" });
        } else if (isText) {
          const { blob } = await api.fetchDocumentPreviewBlob(doc.id);
          const text = await blob.text();
          if (active) setState({ loading: false, error: null, url: null, html: null, text, kind: "text" });
        } else {
          if (active) setState({ loading: false, error: null, url: null, html: null, text: null, kind: "unsupported" });
        }
      } catch (err) {
        if (active) setState({ loading: false, error: err, url: null, html: null, text: null, kind: "error" });
      }
    })();

    return () => {
      active = false;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [doc]);

  const download = async () => {
    try {
      const { blob } = await api.fetchDocumentDownloadBlob(doc.id);
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = doc.file_name || "document";
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
    } catch { /* ignore */ }
  };

  return (
    <Modal
      title={`Preview · ${doc?.file_name || "Document"}`}
      onClose={onClose}
      footer={
        <>
          <span className="muted" style={{ marginRight: "auto", fontSize: 12 }}>
            {doc?.content_type || "file"} · {doc?.file_size ? fmtSize(doc.file_size) : "-"}
          </span>
          {!USE_MOCK && <Button onClick={download}>Download</Button>}
          <Button variant="primary" onClick={onClose}>Close</Button>
        </>
      }
    >
      {state.loading ? <Loading /> : state.error ? <ErrorBox error={state.error} /> : (
        <div style={{ minHeight: 380, maxHeight: "70vh", overflow: "auto", border: "1px solid var(--line)", borderRadius: 8, background: "#f8fafc" }}>
          {state.kind === "pdf" && (
            <iframe
              src={state.url}
              title={doc.file_name}
              style={{ width: "100%", height: "65vh", border: "none", display: "block" }}
            />
          )}
          {state.kind === "image" && (
            <div style={{ display: "flex", justifyContent: "center", alignItems: "center", padding: 16 }}>
              <img src={state.url} alt={doc.file_name} style={{ maxWidth: "100%", maxHeight: "65vh", objectFit: "contain", borderRadius: 6 }} />
            </div>
          )}
          {state.kind === "docx" && (
            <iframe
              srcDoc={state.html}
              sandbox=""
              title={doc.file_name}
              style={{ width: "100%", height: "65vh", border: "none", display: "block", background: "#fff" }}
            />
          )}
          {state.kind === "text" && (
            <pre className="mono" style={{ margin: 0, padding: 16, whiteSpace: "pre-wrap", fontSize: 13 }}>{state.text}</pre>
          )}
          {state.kind === "unsupported" && (
            <div className="empty" style={{ padding: 32 }}>
              Inline preview is not available for this file format. Use the Download button below to view it.
            </div>
          )}
        </div>
      )}
    </Modal>
  );
}
