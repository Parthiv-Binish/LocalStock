import Dexie from "dexie";
export const db=new Dexie("localstock_web");
db.version(1).stores({products:"++id,barcode,sku,name,category,updatedAt",sales:"++id,invoiceNo,createdAt"});
export const money=v=>new Intl.NumberFormat("en-IN",{style:"currency",currency:"INR",maximumFractionDigits:2}).format(Number(v)||0);
export const nextInvoice=()=>"LS-"+new Date().toISOString().slice(0,10).replaceAll("-","")+"-"+Math.random().toString(36).slice(2,6).toUpperCase();