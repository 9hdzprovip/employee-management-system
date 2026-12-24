import { createContext, useContext, useState } from "react";
import { today } from "./format.js";

export const UserContext = createContext(null);
export const useUser = () => useContext(UserContext);

const MonthContext = createContext(null);
const KEY = "month";

// Tháng đang xem dùng chung cho mọi trang và được giữ khi tải lại
export function MonthProvider({ children }) {
    const [month, setMonth] = useState(() => sessionStorage.getItem(KEY) ?? today().slice(0, 7));
    const change = (next) => {
        sessionStorage.setItem(KEY, next);
        setMonth(next);
    };
    return <MonthContext value={[month, change]}>{children}</MonthContext>;
}

export const useMonth = () => useContext(MonthContext);
