const API=import.meta.env.VITE_CATALOG_API_URL||"https://localstock-catalog-api.onrender.com";
export async function lookupBarcode(raw){
 const barcode=String(raw||"").trim();if(!/^\\d{8,14}$/.test(barcode))throw new Error("Barcode must contain 8–14 digits.");
 const controller=new AbortController();const timer=setTimeout(()=>controller.abort(),18000);
 try{const response=await fetch(API+"/v1/lookup?barcode="+encodeURIComponent(barcode),{headers:{Accept:"application/json"},signal:controller.signal,cache:"no-store"});
 const body=await response.json().catch(()=>({}));if(response.status===429)throw new Error(body.detail||"Lookup limit reached. Wait a minute and retry.");
 if(!response.ok)throw new Error(body.detail||"Catalogue service returned "+response.status+".");return body;
 }catch(e){if(e.name==="AbortError")throw new Error("Catalogue lookup timed out. Retry or add the product manually.");if(e instanceof TypeError)throw new Error("Could not reach catalogue service. It may be waking up or browser access may be blocked.");throw e;}finally{clearTimeout(timer);}
}