import React, { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Routes, Route, NavLink, Navigate, useSearchParams, Link } from 'react-router-dom';
import axios from 'axios';
import 'bootstrap/dist/css/bootstrap.min.css';
import './style.css';

const api = axios.create({ baseURL: '/api' });
api.interceptors.request.use(c => {
  const auth = sessionStorage.getItem('auth');
  if (auth) c.headers.Authorization = 'Basic ' + auth;
  return c;
});
const why = e => e.response?.data?.message || (e.response?.status === 401 ? 'Wrong username or password' : 'Request failed. Check the server and try again');
const rs = n => '₹' + Number(n).toLocaleString('en-IN', { minimumFractionDigits: 2 });
const day = s => new Date(s).toLocaleDateString('en-IN');
const colors = { UNPAID: 'danger', PARTIALLY_PAID: 'warning', PAID: 'success' };
const Badge = ({ s }) => <span className={`badge text-bg-${colors[s]}`}>{s.replace('_', ' ')}</span>;
const Input = ({ label, ...p }) => <label className="d-block mb-2">{label}<input className="form-control" required {...p} /></label>;
const Table = ({ head, children }) => <div className="table-responsive"><table className="table align-middle">
  <thead><tr>{head.map(h => <th key={h}>{h}</th>)}</tr></thead><tbody>{children}</tbody></table></div>;

function useData(url) {
  const [data, set] = useState([]);
  const [error, setError] = useState('');
  const load = () => api.get(url).then(r => set(r.data)).catch(e => setError(why(e)));
  useEffect(() => { load(); }, [url]);
  return [data, load, error];
}
const fields = e => Object.fromEntries(new FormData(e.target));

function CustomerForm({ url, button, done }) {
  const [msg, setMsg] = useState('');
  const save = async e => {
    e.preventDefault();
    const form = e.target;
    try { await api.post(url, fields(e)); form.reset(); setMsg('Customer account saved'); done?.(); }
    catch (x) { setMsg(why(x)); }
  };
  return <form onSubmit={save}>
    <Input label="Name" name="name" /><Input label="Mobile number" name="mobile" pattern="[6-9][0-9]{9}" />
    <Input label="Email" name="email" type="email" /><Input label="Address" name="address" />
    <Input label="Password (8 or more characters)" name="password" type="password" minLength="8" />
    <button className="btn btn-primary">{button}</button> <span role="status">{msg}</span>
  </form>;
}

function Login({ onLogin }) {
  const [msg, setMsg] = useState('');
  const [joining, setJoining] = useState(false);
  const [lit, setLit] = useState(true);
  const submit = async e => {
    e.preventDefault();
    const { u, p } = fields(e);
    sessionStorage.setItem('auth', btoa(u + ':' + p));
    try { onLogin((await api.get('/me')).data); }
    catch (x) { sessionStorage.clear(); setMsg(why(x)); }
  };
  return <main className="gate">
    <section className={'scene' + (lit ? ' lit' : '')}>
      <button type="button" className="lamp" aria-pressed={lit} aria-label="Turn the shop lamp on or off" onClick={() => setLit(!lit)}><i /></button>
      <h1>Take it today.<br />Settle when you can.</h1>
      <p>The shop’s credit book, with every purchase confirmed by the customer’s OTP.</p>
    </section>
    <section className="door">
      <h2>{joining ? 'Open your khata' : 'Smart Kirana'}</h2>
      {joining ? <CustomerForm url="/register" button="Create account" /> : <form onSubmit={submit}>
        <Input label="Mobile number (store owner: admin)" name="u" />
        <Input label="Password" name="p" type="password" />
        <button className="btn btn-primary w-100">Log in</button><p role="alert" className="mt-2">{msg}</p>
      </form>}
      <button className="btn btn-link px-0" onClick={() => setJoining(!joining)}>{joining ? 'Back to login' : 'Register as a customer'}</button>
    </section>
  </main>;
}

function Dashboard({ admin }) {
  const base = admin ? '/admin' : '/my';
  const [txns, , error] = useData(base + '/transactions');
  const sum = k => txns.reduce((a, t) => a + Math.round(t[k] * 100), 0) / 100;
  const count = s => txns.filter(t => t.status === s).length;
  const [customers] = useData(admin ? '/admin/customers' : '/my/transactions');
  const total = sum('amount'), paid = sum('paid');
  const due = (Math.round(total * 100) - Math.round(paid * 100)) / 100;
  const share = total ? Math.round(paid / total * 100) : 0;
  const stats = [...(admin ? [['Customers', customers.length]] : []), ['Transactions', txns.length],
    ['Credit purchases', rs(total)], ['Amount paid', rs(paid)], ['Paid', count('PAID')],
    ['Partially paid', count('PARTIALLY_PAID')], ['Unpaid', count('UNPAID')]];
  return <><p role="alert">{error}</p>
    <section className="due">
      <span>{admin ? 'Outstanding across the shop' : 'Your outstanding balance'}</span>
      <strong>{rs(due)}</strong>
      <div className="meter" role="meter" aria-label="Share collected" aria-valuenow={share} aria-valuemin="0" aria-valuemax="100"><i style={{ width: share + '%' }} /></div>
      <span>{share}% of {rs(total)} has been paid</span>
      {admin && <Link to="/new" className="btn btn-primary mt-3">Record a purchase</Link>}
    </section>
    <div className="stats">{stats.map(([k, v]) => <div key={k}><span>{k}</span><b>{v}</b></div>)}</div></>;
}

function Customers() {
  const [list, load] = useData('/admin/customers');
  const [q, setQ] = useState('');
  return <><div className="sheet"><h2 className="h5">Add customer</h2><CustomerForm url="/admin/customers" button="Add customer" done={load} /></div>
    <div className="sheet"><input className="form-control" placeholder="Search by name or mobile" value={q} onChange={e => setQ(e.target.value)} />
      <Table head={['Name', 'Mobile', 'Email', 'Address', '']}>
        {list.filter(c => (c.name + c.mobile).toLowerCase().includes(q.toLowerCase())).map(c => <tr key={c.id}>
          <td>{c.name}</td><td>{c.mobile}</td><td>{c.email}</td><td>{c.address}</td><td><Link to={'/transactions?q=' + c.mobile}>History</Link></td></tr>)}
      </Table></div></>;
}

function NewPurchase() {
  const [customers] = useData('/admin/customers');
  const [otpId, setOtpId] = useState(null);
  const [msg, setMsg] = useState('');
  const [busy, setBusy] = useState(false);
  const run = async fn => { setBusy(true); try { await fn(); } catch (x) { setMsg(why(x)); } setBusy(false); };
  const send = e => { e.preventDefault(); const body = new FormData(e.target);
    run(async () => { setOtpId((await api.post('/admin/otp', body)).data.otpId); setMsg('OTP sent. It expires in 5 minutes'); }); };
  const verify = e => { e.preventDefault(); const body = fields(e);
    run(async () => { await api.post(`/admin/otp/${otpId}/verify`, body); setOtpId(null); setMsg('Purchase saved'); }); };
  return <div className="sheet" style={{ maxWidth: 520 }}>
    {!otpId ? <form onSubmit={send}>
      <label className="d-block mb-2">Customer<select className="form-select" name="customerId" required>
        <option value="">Select a customer</option>{customers.map(c => <option key={c.id} value={c.id}>{c.name} ({c.mobile})</option>)}</select></label>
      <Input label="Amount (₹)" name="amount" type="number" step="0.01" min="0.01" />
      <Input label="Receipt image" name="receipt" type="file" accept="image/jpeg,image/png" />
      <button className="btn btn-primary" disabled={busy}>Send OTP</button>
    </form> : <form onSubmit={verify}>
      <Input label="OTP from customer" name="code" inputMode="numeric" pattern="[0-9]{6}" autoComplete="off" />
      <button className="btn btn-primary" disabled={busy}>Verify and save purchase</button>{' '}
      <button type="button" className="btn btn-outline-secondary" disabled={busy}
        onClick={() => run(async () => { await api.post(`/admin/otp/${otpId}/resend`); setMsg('New OTP sent'); })}>Resend OTP</button>{' '}
      <button type="button" className="btn btn-link" onClick={() => { setOtpId(null); setMsg(''); }}>Cancel</button>
    </form>}
    <p className="mt-3 mb-0" role="status">{msg}</p></div>;
}

function Transactions({ admin }) {
  const base = admin ? '/admin' : '/my';
  const [txns, load] = useData(base + '/transactions');
  const [payments, loadPayments] = useData(base + '/payments');
  const [params] = useSearchParams();
  const [f, setF] = useState({ q: params.get('q') || '', status: '', from: '', to: '' });
  const [openId, setOpen] = useState(null);
  const [receipt, setReceipt] = useState('');
  const [msg, setMsg] = useState('');
  const set = k => e => setF({ ...f, [k]: e.target.value });
  const shown = txns.filter(t => (t.customer.name + t.customer.mobile).toLowerCase().includes(f.q.toLowerCase())
    && (!f.status || t.status === f.status) && (!f.from || t.createdAt.slice(0, 10) >= f.from) && (!f.to || t.createdAt.slice(0, 10) <= f.to));
  const open = txns.find(t => t.id === openId);
  const view = async t => { setOpen(t.id); setMsg(''); setReceipt('');
    try { setReceipt(URL.createObjectURL((await api.get('/receipts/' + t.id, { responseType: 'blob' })).data)); }
    catch { setMsg('Receipt could not be loaded'); } };
  const pay = async e => { e.preventDefault(); const form = e.target;
    try { await api.post(`/admin/transactions/${openId}/payments`, fields(e)); form.reset(); setMsg('Payment recorded'); load(); loadPayments(); }
    catch (x) { setMsg(why(x)); } };
  return <>
    {open && <div className="sheet"><button className="btn-close float-end" aria-label="Close" onClick={() => setOpen(null)} />
      <h2 className="h5">Purchase #{open.id}, {open.customer.name}</h2>
      <p>{rs(open.amount)} on {day(open.createdAt)}. Paid {rs(open.paid)}, balance {rs(open.amount - open.paid)}. <Badge s={open.status} /></p>
      <ul>{payments.filter(p => p.txn.id === open.id).map(p => <li key={p.id}>{rs(p.amount)} paid on {day(p.paidAt)}</li>)}</ul>
      {admin && open.status !== 'PAID' && <form onSubmit={pay} style={{ maxWidth: 300 }}>
        <Input key={open.id} label="Payment received (₹)" name="amount" type="number" step="0.01" min="0.01" />
        <button className="btn btn-primary mb-2">Record payment</button></form>}
      <p role="status">{msg}</p>{receipt && <img src={receipt} alt="Purchase receipt" className="img-fluid" style={{ maxHeight: 500 }} />}</div>}
    <div className="sheet"><div className="row g-2">
      {admin && <div className="col-md"><input className="form-control" aria-label="Search customer" placeholder="Search name or mobile" value={f.q} onChange={set('q')} /></div>}
      <div className="col-md"><select className="form-select" aria-label="Status" value={f.status} onChange={set('status')}>
        <option value="">All statuses</option>{Object.keys(colors).map(s => <option key={s} value={s}>{s.replace('_', ' ')}</option>)}</select></div>
      <div className="col"><input className="form-control" type="date" aria-label="From date" value={f.from} onChange={set('from')} /></div>
      <div className="col"><input className="form-control" type="date" aria-label="To date" value={f.to} onChange={set('to')} /></div></div>
      <Table head={['Date', 'Customer', 'Amount', 'Balance', 'Status', '']}>{shown.map(t => <tr key={t.id}>
        <td>{day(t.createdAt)}</td><td>{t.customer.name}</td><td>{rs(t.amount)}</td><td>{rs(t.amount - t.paid)}</td><td><Badge s={t.status} /></td>
        <td><button className="btn btn-sm btn-outline-success" onClick={() => view(t)}>Details</button></td></tr>)}</Table>
      {!shown.length && <p>No purchases to show.</p>}</div></>;
}

function Payments({ admin }) {
  const [list] = useData((admin ? '/admin' : '/my') + '/payments');
  return <div className="sheet"><Table head={['Date', 'Customer', 'Purchase', 'Amount paid']}>{list.map(p => <tr key={p.id}>
    <td>{day(p.paidAt)}</td><td>{p.txn.customer.name}</td><td>#{p.txn.id}</td><td>{rs(p.amount)}</td></tr>)}</Table></div>;
}

function App() {
  const [me, setMe] = useState(null);
  const [checking, setChecking] = useState(!!sessionStorage.getItem('auth'));
  useEffect(() => { if (checking) api.get('/me').then(r => setMe(r.data)).catch(() => sessionStorage.clear()).finally(() => setChecking(false)); }, []);
  if (checking) return <p className="p-4">Loading…</p>;
  if (!me) return <Login onLogin={setMe} />;
  const admin = me.role === 'ADMIN';
  const links = admin ? [['/', 'Dashboard'], ['/customers', 'Customers'], ['/new', 'New purchase'], ['/transactions', 'Transactions'], ['/payments', 'Payments']]
    : [['/', 'Dashboard'], ['/transactions', 'My purchases'], ['/payments', 'Payment history'], ['/profile', 'Profile']];
  return <BrowserRouter>
    <header className="p-3"><nav className="container d-flex flex-wrap gap-2 align-items-center">
      <strong className="text-white me-auto">Smart Kirana</strong>
      {links.map(([to, label]) => <NavLink key={to} to={to} end>{label}</NavLink>)}
      <button className="btn btn-sm btn-warning" onClick={() => { sessionStorage.clear(); window.location.assign('/'); }}>Log out</button>
    </nav></header>
    <main className="container py-3"><Routes>
      <Route path="/" element={<Dashboard admin={admin} />} />
      <Route path="/transactions" element={<Transactions admin={admin} />} />
      <Route path="/payments" element={<Payments admin={admin} />} />
      {admin && <Route path="/customers" element={<Customers />} />}
      {admin && <Route path="/new" element={<NewPurchase />} />}
      {!admin && <Route path="/profile" element={<div className="sheet">{['name', 'mobile', 'email', 'address'].map(k => <p key={k} className="text-break"><strong className="text-capitalize">{k}:</strong> {me[k]}</p>)}</div>} />}
      <Route path="*" element={<Navigate to="/" />} />
    </Routes></main>
  </BrowserRouter>;
}
createRoot(document.getElementById('root')).render(<App />);
