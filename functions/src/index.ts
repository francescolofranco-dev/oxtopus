import { initializeApp } from "firebase-admin/app";
import { setGlobalOptions } from "firebase-functions/v2";

initializeApp();

// Keep all Functions in us-central1 and capped to stay safely within Firebase's free tier.
setGlobalOptions({
  region: "us-central1",
  maxInstances: 10,
});

export { joinTrip, leaveTrip, removeTripMember } from "./callables/tripCallables";
export { tripCoverPhoto } from "./http/tripCoverPhoto";
export {
  onExpenseWritten,
  onTripDeleted,
  onTripUpdated,
  onUserUpdated,
} from "./triggers/tripTriggers";
