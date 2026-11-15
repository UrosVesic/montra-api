-- Seeds demo receipts into the local Postgres (compose.yaml) for one user.
-- Re-runnable: it first removes this user's previous seed rows (invoice_number like 'SEED-%').
-- Dates are relative to now(), so the current and previous month always have data.
--
-- Usage: ./scripts/seed-local.sh [user-id]     (user-id = the X-User-Id you send; default test-user)

\set ON_ERROR_STOP on

begin;

delete from montra.receipts where user_id = :'user_id' and invoice_number like 'SEED-%';

with seed (n, days_ago, business_name, city, category, total, currency, tx, status, item) as (
    values
    (1,   0, 'Maxi',                 'Beograd',  'GROCERIES',                 4820.50, 'RSD', 'SALE',   'COMPLETE',     'Groceries'),
    (2,   1, 'Wolt',                 'Beograd',  'RESTAURANTS_FOOD_DELIVERY', 1890.00, 'RSD', 'SALE',   'COMPLETE',     'Burger menu'),
    (3,   2, 'NIS Petrol',           'Novi Sad', 'FUEL_TRANSPORT',            7200.00, 'RSD', 'SALE',   'COMPLETE',     'Eurodiesel'),
    (4,   3, 'Benu Apoteka',         'Beograd',  'HEALTH_PHARMACY',           2340.00, 'RSD', 'SALE',   'COMPLETE',     'Vitamins'),
    (5,   5, 'Idea',                 'Beograd',  'GROCERIES',                 3110.20, 'RSD', 'SALE',   'COMPLETE',     'Groceries'),
    (6,   6, 'Gigatron',             'Beograd',  'ELECTRONICS',              12990.00, 'RSD', 'SALE',   'COMPLETE',     'USB-C hub'),
    (7,   8, 'Lilly Drogerie',       'Beograd',  'PERSONAL_CARE',             1560.00, 'RSD', 'SALE',   'COMPLETE',     'Shampoo'),
    (8,  10, 'Cinema City',          'Beograd',  'ENTERTAINMENT',             1400.00, 'RSD', 'SALE',   'COMPLETE',     'Tickets x2'),
    (9,  12, 'Tobacco Kiosk',        'Beograd',  'ALCOHOL_TOBACCO',            620.00, 'RSD', 'SALE',   'COMPLETE',     'Cigarettes'),
    (10, 14, 'Maxi',                 'Beograd',  'GROCERIES',                 5230.00, 'RSD', 'SALE',   'COMPLETE',     'Groceries'),
    (11, 15, 'Maxi',                 'Beograd',  'GROCERIES',                  -540.00, 'RSD', 'REFUND', 'COMPLETE',     'Returned item'),
    (12, 18, 'Unknown shop',         null,       null,                        2750.00, 'RSD', 'SALE',   'NEEDS_REVIEW', 'Unreadable item'),
    (13, 21, 'Zara',                 'Beograd',  'CLOTHING',                  8990.00, 'RSD', 'SALE',   'COMPLETE',     'Jacket'),
    (14, 25, 'Telekom Srbija',       'Beograd',  'UTILITIES_BILLS',           3490.00, 'RSD', 'SALE',   'COMPLETE',     'Internet'),
    (15, 28, 'Lidl',                 'Wien',     'GROCERIES',                   42.75, 'EUR', 'SALE',   'COMPLETE',     'Groceries'),
    (16, 33, 'OBI',                  'Beograd',  'HOUSEHOLD',                 6480.00, 'RSD', 'SALE',   'COMPLETE',     'Drill bits'),
    (17, 36, 'Trattoria Roma',       'Roma',     'RESTAURANTS_FOOD_DELIVERY',   64.00, 'EUR', 'SALE',   'COMPLETE',     'Dinner'),
    (18, 40, 'Gazprom Neft',         'Beograd',  'FUEL_TRANSPORT',            6800.00, 'RSD', 'SALE',   'COMPLETE',     'Eurodiesel'),
    (19, 44, 'Dr Max',               'Beograd',  'HEALTH_PHARMACY',           1980.00, 'RSD', 'SALE',   'COMPLETE',     'Painkillers'),
    (20, 50, 'Tesco',                'London',   'GROCERIES',                   28.90, 'GBP', 'SALE',   'COMPLETE',     'Groceries')
),
inserted as (
    insert into montra.receipts (
        user_id, source, status, business_name, city, pos_time, transaction_type, payments,
        invoice_number, total_amount, category, currency, created_at)
    select :'user_id',
           case when n % 3 = 0 then 'OCR_LLM' else 'FRONTEND_QR' end,
           status, business_name, city,
           date_trunc('day', now()) - make_interval(days => days_ago) + make_interval(hours => 9 + n % 10),
           tx,
           jsonb_build_array(jsonb_build_object('type', 'CARD', 'amount', abs(total))),
           'SEED-' || lpad(n::text, 4, '0'),
           abs(total), category, currency,
           now()
    from seed
    returning id, invoice_number, total_amount
)
insert into montra.receipt_items (receipt_id, line_no, name, quantity, unit_price, total)
select i.id, 1, s.item, 1, i.total_amount, i.total_amount
from inserted i
join seed s on 'SEED-' || lpad(s.n::text, 4, '0') = i.invoice_number;

commit;

select count(*) as seeded_receipts from montra.receipts where user_id = :'user_id' and invoice_number like 'SEED-%';
