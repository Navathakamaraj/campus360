import { useState } from "react";
import { api, USE_MOCK } from "../api/index.js";
import DocumentPreviewModal from "../components/DocumentPreviewModal.jsx";
import { Badge, Button, Card, ErrorBox, Loading, PageHeader, Pagination, Table, fmtDate, fmtSize, useAsync, useToast } from "../components/ui.jsx";

export default function Documents() {
  const [f, setF] = useState({ search: "", upload_status: "" });
  const [page, setPage] = useState(1);
  const list = useAsync(() => api.listDocuments({ ...f, page, pageSize: 20 }), [JSON.stringify(f), page]);
  const [check, setCheck] = useState(null);
  const [uploading, setUploading] = useState(false);
  const [previewDoc, setPreviewDoc] = useState(null);
  const toast = useToast();
  const set = (k) => (e) => { setF({ ...f, [k]: e.target.value }); setPage(1); };

  const tryFile = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;
    if (USE_MOCK) {
      try {
        await api.checkUpload(file);
        setCheck({ ok: true, msg: `${file.name} (${fmtSize(file.size)}) passed the metadata checks. No file was uploaded.` });
      } catch (err) {
        setCheck({ ok: false, msg: `${file.name}: ${err.message}` });
      }
      return;
    }
    setUploading(true);
    try {
      const saved = await api.uploadDocument(file, { label: file.name });
      setCheck({ ok: true, msg: `${saved.file_name} (${fmtSize(saved.file_size)}) uploaded securely and ready to preview.` });
      toast(`Uploaded ${saved.file_name}`);
      list.reload();
    } catch (err) {
      setCheck({ ok: false, msg: `${file.name}: ${err.message}` });
    } finally {
      setUploading(false);
    }
  };

  const remove = async (doc) => {
    try {
      await api.deleteDocument(doc.id);
      toast(`Deleted ${doc.file_name}`);
      list.reload();
    } catch (err) {
      toast(err.message, "error");
    }
  };

  return (
    <>
      <PageHeader title="Documents" subtitle="Upload, review and preview stored documents directly inside the application." />
      <Card title={USE_MOCK ? "Check a file" : "Upload a document"}>
        <p className="muted" style={{ marginTop: 0 }}>
          {USE_MOCK
            ? "PDF, JPG or PNG · up to 5 MB. Only file details are checked here; file contents are not uploaded or inspected."
            : "PDF, DOCX, DOC, JPG, PNG, GIF, WEBP, TXT or CSV · up to 10 MB. Uploaded files are stored securely and can be previewed inline."}
        </p>
        <input
          type="file"
          accept={USE_MOCK ? ".pdf,.jpg,.jpeg,.png" : ".pdf,.docx,.doc,.jpg,.jpeg,.png,.gif,.webp,.txt,.csv"}
          onChange={tryFile}
          disabled={uploading}
          aria-label="Choose a file to upload"
        />
        {uploading && <div className="muted" style={{ marginTop: 8 }}>Uploading…</div>}
        {check && <div className="result-box" style={{ background: check.ok ? "var(--green)" : "var(--red)", color: check.ok ? "var(--green-ink)" : "var(--red-ink)" }}>{check.msg}</div>}
      </Card>
      <Card>
        <div className="filters">
          <input type="search" placeholder="Owner, file name or application no." value={f.search} onChange={set("search")} aria-label="Search documents" />
          <select value={f.upload_status} onChange={set("upload_status")} aria-label="Upload status">
            <option value="">All</option>
            <option value="UPLOADED">Uploaded</option>
            <option value="REJECTED">Rejected</option>
          </select>
        </div>
        {list.loading && !list.data ? <Loading /> : list.error ? <ErrorBox error={list.error} onRetry={list.reload} /> : (
          <>
            <Table
              rows={list.data.items}
              columns={[
                { key: "file_name", label: "File", render: (d) => <strong>{d.file_name}</strong> },
                { key: "owner", label: "Owner" },
                { key: "application_number", label: "Application", render: (d) => <span className="mono">{d.application_number || "-"}</span> },
                { key: "file_size", label: "Size", align: "right", render: (d) => fmtSize(d.file_size) },
                { key: "storage_key", label: "Storage key", render: (d) => <span className="mono muted">{d.storage_key}</span> },
                { key: "uploaded_at", label: "Uploaded", render: (d) => fmtDate(d.uploaded_at) },
                { key: "upload_status", label: "Status", render: (d) => <Badge value={d.upload_status} /> },
                {
                  key: "actions", label: "Actions", align: "right",
                  render: (d) => (
                    <div className="row gap-sm" style={{ justifyContent: "flex-end" }} onClick={(e) => e.stopPropagation()}>
                      {!USE_MOCK && d.upload_status === "UPLOADED" && (
                        <Button variant="primary" onClick={() => setPreviewDoc(d)}>Preview</Button>
                      )}
                      {!USE_MOCK && (
                        <Button variant="danger" onClick={() => remove(d)}>Delete</Button>
                      )}
                    </div>
                  ),
                },
              ]}
            />
            <Pagination page={page} pageSize={20} total={list.data.total} onPage={setPage} />
          </>
        )}
      </Card>
      {previewDoc && <DocumentPreviewModal doc={previewDoc} onClose={() => setPreviewDoc(null)} />}
    </>
  );
}
