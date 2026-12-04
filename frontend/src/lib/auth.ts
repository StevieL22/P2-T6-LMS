import type { RoleName } from "@/types/auth";

export function getDashboardPath(role: RoleName): string {
    switch (role) {
        case "ADMIN":
            return "/admin";
        case "TRAINER":
            return "/trainer";
        case "LEARNER":
            return "/learner";
    }
}