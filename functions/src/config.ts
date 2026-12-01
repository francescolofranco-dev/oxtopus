import { defineSecret, defineString } from "firebase-functions/params";

export const RESEND_API_KEY = defineSecret("RESEND_API_KEY");

export const RESEND_FROM_EMAIL = defineString("RESEND_FROM_EMAIL", {
  default: "Oxtopus <notifications@lofrancolabs.dev>",
});

export const APP_BASE_URL = defineString("APP_BASE_URL", {
  default: "https://lofrancolabs.dev",
});

export function getEmailConfig() {
  return {
    apiKey: RESEND_API_KEY.value(),
    fromEmail: RESEND_FROM_EMAIL.value(),
    appBaseUrl: APP_BASE_URL.value(),
  };
}
