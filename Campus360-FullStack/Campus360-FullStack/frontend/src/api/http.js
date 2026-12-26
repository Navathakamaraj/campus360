// Real Spring Boot backend client. Same method names as mockApi.js.
const BASE = (import.meta.env.VITE_API_URL || "http://localhost:8080").replace(/\/+$/, "");
const STAFF_TOKEN_KEY = "campus360-staff-token";
const PORTAL_TOKEN_KEY = "campus360-portal-token";

let staffToken = null;
let portalToken = null;

try {
  staffToken = sessionStorage.getItem(STAFF_TOKEN_KEY);
  portalToken = sessionStorage.getItem(PORTAL_TOKEN_KEY);
} catch { /* ignore storage errors */ }

function setStaffToken(t) {
  staffToken = t || null;
  try {
    if (staffToken) sessionStorage.setItem(STAFF_TOKEN_KEY, staffToken);
    else sessionStorage.removeItem(STAFF_TOKEN_KEY);
  } catch { /* ignore */ }
}

function setPortalToken(t) {
  portalToken = t || null;
  try {
    if (portalToken) sessionStorage.setItem(PORTAL_TOKEN_KEY, portalToken);
    else sessionStorage.removeItem(PORTAL_TOKEN_KEY);
  } catch { /* ignore */ }
}

function tokenForPath(path) {
  if (path.startsWith("/public/")) return portalToken || staffToken;
  if (path.startsWith("/admin/") || path.startsWith("/uploads/")) return staffToken;
  return staffToken || portalToken;
}

async function req(method, path, body, query) {
  const url = new URL(BASE + path);
  if (query) {
    Object.entries(query).forEach(([k, v]) => {
      if (v !== undefined && v !== "" && v !== null) url.searchParams.set(k, v);
    });
  }
  const activeToken = tokenForPath(path);
  const res = await fetch(url, {
    method,
    headers: {
      "Content-Type": "application/json",
      ...(activeToken ? { Authorization: `Bearer ${activeToken}` } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  const data = res.status === 204 ? null : await res.json().catch(() => null);
  if (!res.ok) {
    const err = new Error(data?.detail?.toString() || data?.message?.toString() || `Request failed (${res.status})`);
    err.status = res.status;
    err.fieldErrors = data?.fieldErrors || null;
    throw err;
  }
  return data;
}

async function reqMultipart(path, formData) {
  const activeToken = tokenForPath(path);
  const res = await fetch(BASE + path, {
    method: "POST",
    headers: { ...(activeToken ? { Authorization: `Bearer ${activeToken}` } : {}) },
    body: formData,
  });
  const data = res.status === 204 ? null : await res.json().catch(() => null);
  if (!res.ok) {
    const err = new Error(data?.detail?.toString() || data?.message?.toString() || `Upload failed (${res.status})`);
    err.status = res.status;
    throw err;
  }
  return data;
}

async function reqBlob(path) {
  const activeToken = tokenForPath(path);
  const res = await fetch(BASE + path, {
    headers: { ...(activeToken ? { Authorization: `Bearer ${activeToken}` } : {}) },
  });
  if (!res.ok) {
    const errData = await res.json().catch(() => null);
    const err = new Error(errData?.detail?.toString() || `Unable to load file (${res.status})`);
    err.status = res.status;
    throw err;
  }
  return {
    blob: await res.blob(),
    contentType: res.headers.get("Content-Type") || "application/octet-stream",
  };
}

async function reqText(path) {
  const activeToken = tokenForPath(path);
  const res = await fetch(BASE + path, {
    headers: { ...(activeToken ? { Authorization: `Bearer ${activeToken}` } : {}) },
  });
  if (!res.ok) {
    const errData = await res.json().catch(() => null);
    const err = new Error(errData?.detail?.toString() || `Unable to load preview (${res.status})`);
    err.status = res.status;
    throw err;
  }
  return res.text();
}

const get = (p, q) => req("GET", p, null, q);
const post = (p, b) => req("POST", p, b);
const patch = (p, b) => req("PATCH", p, b);
const del = (p) => req("DELETE", p);

export const httpApi = {
  login: async (email, password) => {
    const r = await post("/auth/login", { email, password });
    if (!r?.token || typeof r.user?.name !== "string" || !r.user.name.trim()) {
      throw new Error("Login response is missing the authenticated user's name.");
    }
    setStaffToken(r.token);
    return r;
  },
  logout: async () => {
    try { await post("/auth/logout"); } catch { /* ignore */ }
    setStaffToken(null);
    setPortalToken(null);
  },
  restoreUser: (user) => (staffToken ? user : null),

  getDashboard: () => get("/admin/dashboard"),

  listCycles: () => get("/admin/cycles"),
  createCycle: (data) => post("/admin/cycles", data),
  updateCycleStatus: (id, status) => patch(`/admin/cycles/${id}`, { status }),
  compareCycles: () => get("/admin/cycles/compare"),

  listApplications: (q) => get("/admin/applications", q),
  listApplicationIds: (q) => get("/admin/applications/ids", q),
  getApplication: (id) => get(`/admin/applications/${id}`),
  bulkUpdateStatus: (body) => post("/admin/applications/bulk-status", body),
  reviewApplicationDocument: (applicationId, documentId, decision, reason) =>
    post(`/admin/applications/${applicationId}/documents/${documentId}/review`, { decision, reason }),

  listStudents: (q) => get("/admin/students", q),
  graduateStudents: (body) => post("/admin/students/graduate", body),

  searchPersons: (q) => get("/admin/persons", { q }),
  getPersonTimeline: (id) => get(`/admin/persons/${id}/timeline`),

  listCollegeEvents: () => get("/admin/college-events"),
  createCollegeEvent: (data) => post("/admin/college-events", data),
  getAttendance: (id) => get(`/admin/college-events/${id}/attendance`),
  markAttendance: (id, marks) => post(`/admin/college-events/${id}/attendance`, { marks }),
  lookupStudentByMaaId: (maa_id) => get("/admin/students/by-maa-id", { maa_id }),
  markAttendanceByMaaId: (id, maa_id) => post(`/admin/college-events/${id}/attendance/qr`, { maa_id }),
  getVolunteeringAdmin: () => get("/admin/volunteering"),
  createVolunteerOpportunity: (data) => post("/admin/volunteering/opportunities", data),
  reviewVolunteerActivity: (id, decision, reason) => post(`/admin/volunteering/activities/${id}/review`, { decision, reason }),

  listAlumniRegistrations: (q) => get("/admin/alumni-registrations", q),
  reviewAlumniRegistration: (id, decision, reason) => post(`/admin/alumni-registrations/${id}/review`, { decision, reason }),

  listAlumni: (q) => get("/admin/alumni", q),
  getAlumni: (id) => get(`/admin/alumni/${id}`),
  addCareerEntry: (id, data) => post(`/admin/alumni/${id}/careers`, data),
  listCompanies: () => get("/admin/companies"),
  mergeCompanies: (normalized_name) => post("/admin/companies/merge", { normalized_name }),
  normalizePreview: (name) => get("/admin/companies/normalize", { name }).then((r) => r.normalized_name),

  listDocuments: (q) => get("/admin/documents", q),
  checkUpload: (file) => post("/uploads/presign", { file_name: file.name, content_type: file.type, file_size: file.size }),
  uploadDocument: (file, { applicationId, docType, label } = {}) => {
    const fd = new FormData();
    fd.append("file", file);
    if (applicationId) fd.append("application_id", String(applicationId));
    if (docType) fd.append("doc_type", docType);
    if (label) fd.append("label", label);
    return reqMultipart("/documents/upload", fd);
  },
  uploadApplicationDocument: (applicationId, file, docType, label) => {
    const fd = new FormData();
    fd.append("file", file);
    fd.append("doc_type", docType);
    if (label) fd.append("label", label);
    return reqMultipart(`/public/applications/${applicationId}/documents`, fd);
  },
  uploadVolunteerDocument: (file) => {
    const fd = new FormData();
    fd.append("file", file);
    return reqMultipart("/public/student/volunteering/activities/document", fd);
  },
  fetchDocumentPreviewBlob: (id) => reqBlob(`/documents/${id}/preview`),
  fetchDocumentDownloadBlob: (id) => reqBlob(`/documents/${id}/download`),
  fetchDocumentPreviewHtml: (id) => reqText(`/documents/${id}/preview-html`),
  deleteDocument: (id) => del(`/documents/${id}`),

  listDomainEvents: (q) => get("/admin/events", q),
  listConsumers: () => get("/admin/events/consumers"),
  replay: (consumer_name, mode, from_time) => post("/admin/events/replay", { consumer_name, mode, from_time }),
  appendEvent: (body) => post("/admin/events", body),

  listStudentsForAlumni: (q) => get("/admin/alumni/candidates", { q }),
  addAlumniFromStudent: (body) => post("/admin/alumni", body),

  // public applicant portal (protected by scoped portal JWT issued by verify-otp)
  requestApplicantOtp: (email) => post("/public/applicant/request-otp", { email }),
  verifyApplicantOtp: async (email, code) => {
    const r = await post("/public/applicant/verify-otp", { email, code });
    if (r?.token) setPortalToken(r.token);
    return r;
  },
  applicantLookup: (email) => post("/public/applicant/lookup", { email }),
  applicantSubmit: (email, form) => post("/public/applications", { email, ...form }),
  updateStudentProfile: (email, profile) => post("/public/student/profile", { email, ...profile }),
  updateAlumniCareerStatus: (email, career) => post("/public/alumni/career-status", { email, ...career }),
  updateStudentVolunteering: (email, volunteering_details) => post("/public/student/volunteering", { email, volunteering_details }),
  listStudentVolunteerOpportunities: (email) => post("/public/student/volunteering/opportunities", { email }),
  joinVolunteerOpportunity: (email, id) => post("/public/student/volunteering/opportunities/join", { email, opportunity_id: id }),
  listStudentVolunteerActivities: (email) => post("/public/student/volunteering/activities/list", { email }),
  addStudentVolunteerActivity: (email, activity) => post("/public/student/volunteering/activities", { email, ...activity }),

  listRejected: (q) => get("/admin/applications/rejected", q),
  importStatus: (body) => post("/admin/applications/import-status", body),

  meta: () => get(staffToken ? "/admin/meta" : "/public/meta"),
};
