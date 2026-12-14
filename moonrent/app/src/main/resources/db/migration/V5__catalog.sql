CREATE TABLE location (
  id       uuid PRIMARY KEY,
  city     text NOT NULL,
  name     text NOT NULL UNIQUE,
  address  text NOT NULL,
  lat      double precision NOT NULL,
  lng      double precision NOT NULL
);

CREATE TABLE car (
  id             uuid PRIMARY KEY,
  brand          text NOT NULL,
  model          text NOT NULL,
  year           integer NOT NULL,
  car_class      text NOT NULL,
  transmission   text NOT NULL,
  fuel           text NOT NULL,
  seats          integer NOT NULL,
  price_per_day  numeric(12, 2) NOT NULL,
  photo          text NOT NULL,
  description    text NOT NULL,
  location_id    uuid NOT NULL REFERENCES location (id),
  active         boolean NOT NULL DEFAULT true,
  created_at     timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT car_class_known CHECK (car_class IN ('ECONOMY', 'COMFORT', 'SUV', 'MINIVAN', 'PREMIUM')),
  CONSTRAINT car_transmission_known CHECK (transmission IN ('AUTOMATIC', 'MANUAL')),
  CONSTRAINT car_fuel_known CHECK (fuel IN ('PETROL', 'DIESEL', 'HYBRID', 'ELECTRIC')),
  CONSTRAINT car_seats_valid CHECK (seats BETWEEN 2 AND 9),
  CONSTRAINT car_price_positive CHECK (price_per_day > 0)
);

CREATE INDEX car_location_idx ON car (location_id);
CREATE INDEX car_class_idx ON car (car_class);

INSERT INTO location (id, city, name, address, lat, lng) VALUES
  (gen_random_uuid(), 'Almaty', 'Almaty Center', 'Dostyk Ave 120', 43.2389, 76.9450),
  (gen_random_uuid(), 'Almaty', 'Almaty Airport', 'Airport Road 2', 43.3521, 77.0405),
  (gen_random_uuid(), 'Astana', 'Astana Center', 'Mangilik El Ave 18', 51.1282, 71.4304),
  (gen_random_uuid(), 'Astana', 'Astana Airport', 'Kabanbay Batyr Ave 119', 51.0222, 71.4669),
  (gen_random_uuid(), 'Shymkent', 'Shymkent Central', 'Tauke Khan Ave 44', 42.3417, 69.5901);

INSERT INTO car (id, brand, model, year, car_class, transmission, fuel, seats, price_per_day, photo, description, location_id)
SELECT gen_random_uuid(), v.brand, v.model, v.year, v.car_class, v.transmission, v.fuel, v.seats, v.price,
       v.photo, v.description, l.id
FROM (VALUES
  ('Kia', 'Rio', 2022, 'ECONOMY', 'AUTOMATIC', 'PETROL', 5, 15000, '/img/cars/kia-rio.svg',
   'Compact and easy to park. A smart choice for city trips and daily errands.', 'Almaty Airport'),
  ('Volkswagen', 'Polo', 2022, 'ECONOMY', 'AUTOMATIC', 'PETROL', 5, 16000, '/img/cars/volkswagen-polo.svg',
   'A tidy hatchback with a calm ride and a surprisingly big trunk.', 'Almaty Center'),
  ('Hyundai', 'Solaris', 2021, 'ECONOMY', 'MANUAL', 'PETROL', 5, 13000, '/img/cars/hyundai-solaris.svg',
   'Simple, reliable and light on fuel. The budget pick for a week in the city.', 'Astana Center'),
  ('Chevrolet', 'Cobalt', 2021, 'ECONOMY', 'MANUAL', 'PETROL', 5, 11000, '/img/cars/chevrolet-cobalt.svg',
   'The lowest price in the fleet with a roomy cabin for the family.', 'Shymkent Central'),
  ('Toyota', 'Camry', 2023, 'COMFORT', 'AUTOMATIC', 'PETROL', 5, 28000, '/img/cars/toyota-camry.svg',
   'A quiet business sedan with a soft ride for long highway drives.', 'Almaty Center'),
  ('Skoda', 'Octavia', 2023, 'COMFORT', 'AUTOMATIC', 'PETROL', 5, 24000, '/img/cars/skoda-octavia.svg',
   'A large liftback with a huge trunk, ideal for luggage and road trips.', 'Astana Airport'),
  ('Hyundai', 'Elantra', 2022, 'COMFORT', 'AUTOMATIC', 'PETROL', 5, 20000, '/img/cars/hyundai-elantra.svg',
   'Modern, efficient and well equipped. A comfortable sedan for every day.', 'Shymkent Central'),
  ('Hyundai', 'Tucson', 2023, 'SUV', 'AUTOMATIC', 'PETROL', 5, 35000, '/img/cars/hyundai-tucson.svg',
   'A confident crossover with a high seating position and a bright cabin.', 'Almaty Center'),
  ('Toyota', 'RAV4', 2024, 'SUV', 'AUTOMATIC', 'HYBRID', 5, 42000, '/img/cars/toyota-rav4.svg',
   'A hybrid SUV that is quiet, frugal and ready for mountain roads.', 'Almaty Airport'),
  ('Nissan', 'Qashqai', 2022, 'SUV', 'AUTOMATIC', 'PETROL', 5, 30000, '/img/cars/nissan-qashqai.svg',
   'An easy to drive crossover with good visibility and modern assistants.', 'Astana Center'),
  ('Toyota', 'Land Cruiser Prado', 2022, 'SUV', 'AUTOMATIC', 'DIESEL', 7, 65000, '/img/cars/toyota-land-cruiser-prado.svg',
   'A seven seat off-road legend for big groups and rough roads.', 'Astana Center'),
  ('Toyota', 'Alphard', 2021, 'MINIVAN', 'AUTOMATIC', 'PETROL', 7, 75000, '/img/cars/toyota-alphard.svg',
   'A lounge on wheels with captain seats for airport transfers and families.', 'Almaty Airport'),
  ('Kia', 'Carnival', 2022, 'MINIVAN', 'AUTOMATIC', 'DIESEL', 8, 48000, '/img/cars/kia-carnival.svg',
   'Eight seats and sliding doors, built for a whole team or a big family.', 'Shymkent Central'),
  ('Mercedes-Benz', 'E-Class', 2023, 'PREMIUM', 'AUTOMATIC', 'PETROL', 5, 85000, '/img/cars/mercedes-benz-e-class.svg',
   'Executive comfort with a refined cabin for important days.', 'Almaty Center'),
  ('BMW', '5 Series', 2022, 'PREMIUM', 'AUTOMATIC', 'PETROL', 5, 90000, '/img/cars/bmw-5-series.svg',
   'A sporty executive sedan that is as fun to drive as it is comfortable.', 'Astana Airport'),
  ('Tesla', 'Model 3', 2023, 'PREMIUM', 'AUTOMATIC', 'ELECTRIC', 5, 70000, '/img/cars/tesla-model-3.svg',
   'Fully electric, quick and silent, with a minimalist cabin.', 'Astana Center')
) AS v(brand, model, year, car_class, transmission, fuel, seats, price, photo, description, location_name)
JOIN location l ON l.name = v.location_name;
