import { Suspense } from "react";
import { Browse } from "@/components/Browse";

export default function Page() {
  return <Suspense><Browse title="shop" selling={true} /></Suspense>;
}
