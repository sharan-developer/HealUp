import { createContext, useContext } from "react";
import type { Data } from "../types";
export const Context = createContext<{
  d: Data;
  q: string;
  save: (
    url: string,
    data?: any,
    method?: string,
    message?: string,
  ) => Promise<boolean>;
  go: (path: string) => void;
}>(null!);
export const usePortal = () => useContext(Context);
