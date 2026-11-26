Hello, I am Daniel Cheah! Thank you for the oppurtunity to complete this take home assessment.

# Notes
## What I changed
For my pull request, the changes are as follows:

-  Added a redemption limit check, which compares against the user's current redemption count and the limit set inside the database. The user's redemption count is obtained by totaling the number of records for the provided campaign and user ID. Vouchers that were voided after redemption are ignored, as the user would have received the voucher's benefit before it was voided.
-  To avoid concurrent redemptions from a single user that would breach the redemption limit (multiple browser sessions or devices), a `PESSIMISTIC_WRITE` lock will be done on the campaign table's queried row on every redemption attempt. This reserves the campaign's vouchers to the current redemption attempt, and will be released once the attempt is completed (regardless if it succeeded or failed).
- With the above change, audit records now wait for a `RedemptionCompletedEvent` to be published before the record is sent to Prizm's audit server. This ensures that only successful redemptions are recorded, as the event will only get published if the redeem function's transaction is committed or rolled back.
- Added redeem failure reason codes that will be returned on every failed redeem attempt. Besides making the failure reason easily distinguishable, this could be used for a future enhancements where further actions can be done on a failed redemption attempt (i.e. suggest other available vouchers).
- Updated the database schema and models with the necessary variables and methods for implementing this redemption limit.
- Added tests for the new redemption flows.

## Anything I noticed but deliberately did not change
Within `CampaignStatsService`, I noticed that a `getStats` call uses a for loop to sum up the number of redeemed and active vouchers. While this might not be an issue for a smaller voucher database, a large database will slow down this process as the loop has to iterate through all of the available vouchers.

Apart from this not being part of the requirements, changing the logic for calculating the total redeemed and active vouchers would have required more time. As such, I left it as it for my assessment.

## What I'd do next if I had another day
If I had another day, besides updating `CampaignStatsService`'s totalling logic, I'd like to improve the Campaign and Voucher controllers.

Currently, there is no way to add a new campaign or voucher for an existing campaign. While I can assume that additions like these would be done directly on the database, having a method to add campaigns/vouchers via the backend API will be more convenient and possibly more secure, as an interface/separate application to manage these campaigns and vouchers can be introduced for clients, which would require authentication before it can be accessed.

Besides that, there is no endpoint to check whether an individual voucher is active, redeemed or voided. The only way to know a voucher's status is by test redeeming it (which may consume active vouchers) or checking in the database (which requires access to the database). I would add an endpoint, which returns a vouchers status upon being called.

Lastly, I would like to secure the controllers by scope limiting them with something like Spring Security. The controllers are currently open to all, including the redeem and void endpoints. This means that anyone that can access the backend will be able to redeem or void vouchers, disrupting the client's campaign. By scope limiting these endpoints, I can ensure that the endpoints can only be called by select people or services.

## Short reflections
### What did I got wrong first, and how did I notice?
What I got wrong at first isn't related to the code or logic, but rather the setup of my local Java environment. As I am working on a computer that has never been used to develop Java + Spring Boot applications before, I initially blindly installed and configured dependencies based on my IDE's suggestions. Doing this, I ran into this error when trying to run the application:
``` 
BUG! exception in phase 'semantic analysis' in source unit '_BuildScript_' Unsupported class file major version 69 > Unsupported class file major version 69
```

At first, I wasn't able to figure out the problem. After going through the gradle files, I realized that the current gradle version being used is 8.7 and the Java version I should use is 17. Following my IDE, I had mistakenly installed version 25. My issue was resolved after I installed the version 17 JDK from Eclipse Temurin :)

### Which AI suggestion did I reject, and why?
When defining the database schema and models, Claude Opus 5.5 had suggested to hardcode the maximum redemptions per user to 2 in the Java backend. If this was done, every campaign's voucher redemption limit will be set to 2 and the maximum redemption value from the database will be ignored. As I need the default value to be used if a limit wasn't set, while allowing for a different redemption limit for new campaigns, I rejected the AI's suggestion and just had the limit be set at the database.

### What took me the longest?
The part that took me the longest was actually the setup. As I mentioned, I was working on a laptop that had never been used to develop Java + Spring Boot applications before. It took me almost an hour to set up my local environment. 
