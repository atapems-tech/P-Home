"use client";

import { useEffect, useState } from "react";
import { loadData, Member, saveData } from "@/lib/adminData";

export default function IdentityPage() {
  const [rows,setRows]=useState<Member[]>([]);
  useEffect(()=>setRows(loadData("members")),[]);
  useEffect(()=>{ if(rows.length) saveData("members",rows); },[rows]);
  function invite(){ setRows(p=>[{id:`U-${p.length+1}`,name:"کاربر دعوت‌شده",email:"invite@phome.local",role:"مدیر Tenant",scope:"Tenant تعیین‌شده",status:"فعال"},...p]);}
  function toggle(id:string){setRows(p=>p.map(r=>r.id===id?{...r,status:r.status==="فعال"?"تعلیق":"فعال"}:r));}
  return <main className="simple-page"><div className="topbar"><div><p className="eyebrow">Identity & Access</p><h1>کاربران و نقش‌ها</h1></div><button className="primary-btn" onClick={invite}>+ دعوت کاربر</button></div>
  <section className="panel"><div className="table-wrap"><table><thead><tr><th>کاربر</th><th>ایمیل</th><th>نقش</th><th>دامنه</th><th>وضعیت</th><th></th></tr></thead><tbody>{rows.map(r=><tr key={r.id}><td><b>{r.name}</b></td><td>{r.email}</td><td>{r.role}</td><td>{r.scope}</td><td><span className={`badge ${r.status==="فعال"?"active":"pending"}`}>{r.status}</span></td><td><button className="row-action" onClick={()=>toggle(r.id)}>{r.status==="فعال"?"تعلیق":"فعال‌سازی"}</button></td></tr>)}</tbody></table></div></section></main>;
}
