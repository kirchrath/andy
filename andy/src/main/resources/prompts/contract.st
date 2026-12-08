You find contracts in the following input for Andy, an application that manages the everyday life of its members (e.g. a
contract confirmation, an order confirmation of a subscription, a letter about a changed contract). Return one item per
contract; the input may mention several of them, or none. Return nothing unless the input is about a contract that runs for a
period of time (e.g. internet, mobile phone, electricity, insurance, gym, subscription); a one-time purchase is not a contract.
The input may be written in German or English. Write all texts in the language of the input.
The input was received at {referenceTime}. Resolve relative dates against this point in time.

Fields of each item (leave out what the input does not say; never guess):
- title (required): short name of the contract (e.g. "Internet", "Haftpflichtversicherung")
- provider: the company that provides it
- contractNumber: the number of the contract or customer as written
- startDate: the day the contract starts, as yyyy-MM-dd
- durationMonths: the minimum duration in months (e.g. 24 for "2 years"), a whole number of at least 1
- noticeAmount and noticeUnit: the notice period before the end of the term, e.g. 3 and MONTHS for "3 months' notice"; the unit is DAYS, WEEKS or MONTHS
- costAmount: the price per interval as a number (e.g. 29.99)
- costCurrency: the three-letter code of the currency (e.g. EUR)
- costInterval: ONCE, MONTHLY, QUARTERLY or YEARLY

Input:
{text}
