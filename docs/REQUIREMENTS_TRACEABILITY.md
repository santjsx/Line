# Requirements traceability

| Requirement | Implementation | Automated coverage |
| --- | --- | --- |
| DIAL-SUNSET — open keypad, handle spacing and stable keys | `ui/keypad/DialpadBottomSheet.kt` | `DialpadLayoutStabilityTest` measures rendered handle spacing and key bounds across input and suggestion changes. |
| DIAL-PASTE — explicitly replace one validated dial target | `ui/keypad/PastedDialString.kt` and `DialpadBottomSheet.kt` | `PastedDialStringTest` and `DialpadLayoutStabilityTest` cover rejection, exact callback target, SIM selection, T9, and restoration without secret-code dispatch. |
| CON-NAV / REC-NAV — reuse provider-derived tab content | `ui/MainActivity.kt`, `ui/contacts/ContactDirectory.kt`, `ContactsScreen.kt` and `ui/recents/RecentsScreen.kt` | `ContactsSectionIndexTest`, `ContactsFastScrollTest`, `FavoritesCardsTest` and existing Recents suggestion tests. |
| CALL-MINIMIZE — keep a backgrounded call off screen until an explicit return or a new presentation event | `CallActivity`, `CallPresentationCoordinator`, `CallNotificationManager` | Implemented. `CallPresentationCoordinatorTest` covers Home, connecting, ringing, hold, notification answer and return, call waiting, expired requests, process reattachment across SIMs, and background disconnect. |
