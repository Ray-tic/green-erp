import type { ReactNode } from "react";
import { hasRole } from "./auth";

export default function Can({ role, children }: { role: string; children: ReactNode }) {
  return hasRole(role) ? <>{children}</> : null;
}
