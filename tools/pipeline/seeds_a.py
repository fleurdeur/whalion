# Whalion static content seeds: geography, history, celebrities.
# Lists are roughly ordered from most-famous to most-obscure so the pipeline can
# derive a commonness rank without live corpus access in this offline build.

POOLS = {}

def add(key, genre, sub, noun, base, items):
    POOLS[key] = dict(genre=genre, sub=sub, noun=noun, base=base,
                      items=[x.strip() for x in items.strip().split("\n") if x.strip()])

add("countries", "geo", "Countries", "country", "A country", """
United States
China
India
Brazil
Russia
Japan
United Kingdom
France
Germany
Canada
Australia
Italy
Mexico
Spain
South Korea
Indonesia
Turkey
Saudi Arabia
Argentina
Egypt
South Africa
Nigeria
Iran
Thailand
Vietnam
Poland
Ukraine
Netherlands
Sweden
Norway
Switzerland
Greece
Portugal
Belgium
Austria
Denmark
Finland
Ireland
New Zealand
Israel
Pakistan
Bangladesh
Philippines
Malaysia
Singapore
Colombia
Chile
Peru
Venezuela
Cuba
Morocco
Algeria
Kenya
Ethiopia
Ghana
Tanzania
Uganda
Zimbabwe
Botswana
Namibia
Madagascar
Senegal
Mali
Niger
Chad
Sudan
Libya
Tunisia
Jordan
Lebanon
Iraq
Syria
Afghanistan
Nepal
Sri Lanka
Myanmar
Cambodia
Laos
Mongolia
Kazakhstan
Uzbekistan
Turkmenistan
Kyrgyzstan
Tajikistan
Azerbaijan
Armenia
Georgia
Romania
Bulgaria
Hungary
Czechia
Slovakia
Slovenia
Croatia
Bosnia and Herzegovina
Serbia
Montenegro
North Macedonia
Albania
Kosovo
Moldova
Belarus
Lithuania
Latvia
Estonia
Iceland
Luxembourg
Malta
Monaco
Liechtenstein
San Marino
Vatican City
Andorra
Cyprus
Bhutan
Maldives
Brunei
East Timor
Papua New Guinea
Fiji
Samoa
Tonga
Vanuatu
Solomon Islands
Micronesia
Palau
Marshall Islands
Nauru
Kiribati
Tuvalu
Yemen
Oman
United Arab Emirates
Qatar
Kuwait
Bahrain
Guatemala
Honduras
El Salvador
Nicaragua
Costa Rica
Panama
Belize
Jamaica
Haiti
Dominican Republic
Trinidad and Tobago
Barbados
Bahamas
Saint Lucia
Grenada
Dominica
Saint Vincent and the Grenadines
Antigua and Barbuda
Saint Kitts and Nevis
Guyana
Suriname
Paraguay
Uruguay
Bolivia
Ecuador
Benin
Burkina Faso
Cape Verde
Ivory Coast
Cameroon
Central African Republic
Republic of the Congo
Democratic Republic of the Congo
Equatorial Guinea
Gabon
Gambia
Guinea
Guinea-Bissau
Liberia
Malawi
Mauritania
Mauritius
Mozambique
Rwanda
Sao Tome and Principe
Seychelles
Sierra Leone
Somalia
South Sudan
Eswatini
Togo
Zambia
Comoros
Djibouti
Eritrea
Lesotho
Burundi
Angola
North Korea
""")

add("capitals", "geo", "Capital Cities", "world capital", "A world capital city", """
London
Paris
Tokyo
Washington, D.C.
Beijing
Moscow
Rome
Madrid
Berlin
Ottawa
Canberra
Brasilia
New Delhi
Cairo
Mexico City
Buenos Aires
Seoul
Bangkok
Jakarta
Manila
Hanoi
Singapore
Kuala Lumpur
Islamabad
Tehran
Baghdad
Riyadh
Abu Dhabi
Doha
Kuwait City
Amman
Beirut
Damascus
Jerusalem
Ankara
Istanbul
Athens
Lisbon
Dublin
Edinburgh
Cardiff
Belfast
Amsterdam
Brussels
Vienna
Prague
Budapest
Warsaw
Kyiv
Minsk
Vilnius
Riga
Tallinn
Helsinki
Stockholm
Oslo
Copenhagen
Reykjavik
Bern
Luxembourg City
Valletta
Monaco
Vaduz
San Marino
Vatican City
Andorra la Vella
Nicosia
Sarajevo
Belgrade
Podgorica
Skopje
Tirana
Pristina
Chisinau
Sofia
Bucharest
Zagreb
Ljubljana
Bratislava
Yerevan
Tbilisi
Baku
Astana
Tashkent
Ashgabat
Bishkek
Dushanbe
Ulaanbaatar
Kathmandu
Thimphu
Dhaka
Colombo
Sri Jayawardenepura Kotte
Yangon
Naypyidaw
Phnom Penh
Vientiane
Havana
Kingston
Port-au-Prince
Santo Domingo
Guatemala City
Tegucigalpa
San Salvador
Managua
San Jose
Panama City
Belmopan
Nassau
Bridgetown
Port of Spain
Kingstown
Castries
Saint George's
Roseau
Basseterre
Saint John's
Georgetown
Paramaribo
Caracas
Bogota
Quito
Lima
La Paz
Santiago
Montevideo
Asuncion
Rabat
Algiers
Tunis
Tripoli
Khartoum
Juba
Cairo
Addis Ababa
Asmara
Djibouti
Mogadishu
Nairobi
Kampala
Kigali
Bujumbura
Dar es Salaam
Dodoma
Lusaka
Harare
Gaborone
Windhoek
Maputo
Antananarivo
Port Louis
Victoria
Moroni
Maseru
Mbabane
Lobamba
Pretoria
Cape Town
Bloemfontein
Abuja
Lagos
Accra
Lome
Cotonou
Ouagadougou
Bamako
Niamey
N'Djamena
Yaounde
Libreville
Brazzaville
Kinshasa
Bangui
Malabo
Sao Tome
Praia
Bissau
Conakry
Freetown
Monrovia
Yamoussoukro
Dakar
Banjul
Nouakchott
Wellington
Suva
Apia
Nuku'alofa
Port Vila
Honiara
Palikir
Koror
Melekeok
Majuro
Yaren
Tarawa
Funafuti
Port Moresby
Dili
Bandar Seri Begawan
Male
Kabul
""")

add("us_states", "geo", "U.S. States", "U.S. state", "A U.S. state", """
California
Texas
Florida
New York
Illinois
Pennsylvania
Ohio
Georgia
North Carolina
Michigan
New Jersey
Virginia
Washington
Arizona
Massachusetts
Tennessee
Indiana
Missouri
Maryland
Wisconsin
Colorado
Minnesota
South Carolina
Alabama
Louisiana
Kentucky
Oregon
Oklahoma
Connecticut
Utah
Iowa
Nevada
Arkansas
Mississippi
Kansas
New Mexico
Nebraska
Idaho
West Virginia
Hawaii
New Hampshire
Maine
Montana
Rhode Island
Delaware
South Dakota
North Dakota
Alaska
Vermont
Wyoming
""")

add("us_cities", "geo", "American Cities", "American city", "An American city", """
New York City
Los Angeles
Chicago
Houston
Phoenix
Philadelphia
San Antonio
San Diego
Dallas
San Jose
Austin
Jacksonville
Fort Worth
Columbus
Charlotte
Indianapolis
San Francisco
Seattle
Denver
Washington
Nashville
Oklahoma City
El Paso
Boston
Portland
Las Vegas
Detroit
Memphis
Louisville
Baltimore
Milwaukee
Albuquerque
Tucson
Fresno
Mesa
Sacramento
Atlanta
Kansas City
Colorado Springs
Miami
Raleigh
Omaha
Long Beach
Virginia Beach
Oakland
Minneapolis
Tulsa
Tampa
Arlington
New Orleans
Wichita
Cleveland
Bakersfield
Aurora
Anaheim
Honolulu
Santa Ana
Riverside
Corpus Christi
Lexington
Stockton
St. Louis
Pittsburgh
Saint Paul
Cincinnati
Anchorage
Henderson
Greensboro
Plano
Newark
Lincoln
Orlando
Irvine
Toledo
Jersey City
Chula Vista
Durham
Fort Wayne
St. Petersburg
Laredo
Buffalo
Madison
Lubbock
Chandler
Scottsdale
Reno
Glendale
Gilbert
Winston-Salem
Norfolk
Chesapeake
Garland
Irving
Hialeah
Fremont
Boise
Richmond
Baton Rouge
Spokane
Des Moines
Tacoma
San Bernardino
Modesto
Fontana
Santa Clarita
Birmingham
Oxnard
Fayetteville
Rochester
Moreno Valley
Shreveport
Salt Lake City
Huntsville
Tallahassee
Grand Rapids
Knoxville
Worcester
Newport News
Cape Coral
Providence
Springfield
Eugene
Salem
Peoria
Sioux Falls
Chattanooga
Savannah
Charleston
Asheville
Santa Fe
Boulder
Ann Arbor
Berkeley
Palo Alto
Mountain View
Cupertino
Sunnyvale
Redmond
Bellevue
Evanston
Naperville
Overland Park
Norman
Lawrence
Ames
Ithaca
Burlington
Portland
Missoula
Bozeman
Flagstaff
Sedona
Taos
Aspen
Vail
Key West
Nantucket
Martha's Vineyard
Carmel-by-the-Sea
Monterey
Santa Barbara
Palm Springs
Lake Tahoe
""")

add("world_cities", "geo", "World Cities", "world city", "A city outside the United States", """
London
Paris
Tokyo
Beijing
Shanghai
Delhi
Mumbai
Cairo
Istanbul
Moscow
Sao Paulo
Buenos Aires
Mexico City
Lagos
Jakarta
Seoul
Bangkok
Dubai
Singapore
Hong Kong
Rome
Madrid
Barcelona
Berlin
Amsterdam
Vienna
Prague
Budapest
Athens
Lisbon
Dublin
Edinburgh
Manchester
Toronto
Vancouver
Montreal
Sydney
Melbourne
Auckland
Rio de Janeiro
Bogota
Lima
Santiago
Havana
Cape Town
Johannesburg
Nairobi
Casablanca
Marrakesh
Tunis
Algiers
Accra
Addis Ababa
Dar es Salaam
Kinshasa
Luanda
Karachi
Lahore
Dhaka
Kathmandu
Colombo
Yangon
Hanoi
Ho Chi Minh City
Phnom Penh
Kuala Lumpur
Manila
Taipei
Osaka
Kyoto
Sapporo
Busan
Pyongyang
Ulaanbaatar
Tashkent
Almaty
Tehran
Baghdad
Riyadh
Doha
Jerusalem
Tel Aviv
Beirut
Amman
Damascus
Ankara
Baku
Yerevan
Tbilisi
Kyiv
Warsaw
Krakow
Vilnius
Riga
Tallinn
Helsinki
Stockholm
Oslo
Copenhagen
Reykjavik
Zurich
Geneva
Munich
Hamburg
Cologne
Frankfurt
Stuttgart
Dresden
Leipzig
Salzburg
Innsbruck
Venice
Florence
Milan
Naples
Turin
Bologna
Genoa
Verona
Nice
Marseille
Lyon
Bordeaux
Toulouse
Strasbourg
Brussels
Bruges
Ghent
Rotterdam
The Hague
Utrecht
Eindhoven
Porto
Seville
Valencia
Granada
Bilbao
Malaga
Palma
Reykjavik
Gothenburg
Bergen
Aarhus
Helsinki
Tampere
Rovaniemi
""")

add("rivers", "geo", "Rivers", "river", "A river", """
Nile
Amazon
Yangtze
Mississippi
Missouri
Yenisei
Ob
Yellow River
Congo
Amur
Lena
Mekong
Mackenzie
Niger
Volga
Danube
Euphrates
Tigris
Indus
Ganges
Brahmaputra
Murray
Zambezi
Rhine
Elbe
Seine
Thames
Loire
Rhone
Po
Tagus
Ebro
Douro
Dnieper
Don
Ural
Colorado
Rio Grande
Columbia
Ohio
Tennessee
Arkansas
Snake
Platte
Yukon
Orinoco
Parana
Sao Francisco
Irrawaddy
Salween
Chao Phraya
Pearl River
Han River
Huai
Songhua
Kolyma
Vistula
Oder
Neva
Dniester
Tisza
Sava
Drava
Moselle
Main
Weser
Loire
Garonne
Marne
Oise
Severn
Avon
Clyde
Shannon
Tay
Tweed
Wye
Liffey
Ebro
Guadalquivir
Minho
Tejo
Oder
""")

add("mountains", "geo", "Mountains", "mountain", "A mountain or mountain range", """
Mount Everest
K2
Kangchenjunga
Lhotse
Makalu
Cho Oyu
Dhaulagiri
Manaslu
Nanga Parbat
Annapurna
Gasherbrum I
Broad Peak
Shishapangma
Denali
Aconcagua
Mount Kilimanjaro
Mount Elbrus
Vinson Massif
Puncak Jaya
Mont Blanc
Matterhorn
Eiger
Jungfrau
Mount Fuji
Mount Rainier
Mount Whitney
Mount Elbert
Mauna Kea
Mount Olympus
Mount Etna
Mount Vesuvius
Popocatepetl
Cotopaxi
Chimborazo
Huascaran
Ojos del Salado
Table Mountain
Ben Nevis
Snowdon
Scafell Pike
Zugspitze
Grossglockner
Triglav
Mount Kenya
Mount Stanley
Mount Wilhelm
Mount Kosciuszko
The Rockies
The Andes
The Alps
The Himalayas
The Pyrenees
The Urals
The Caucasus
The Appalachians
The Atlas Mountains
The Carpathians
The Balkans
The Dolomites
The Sierra Nevada
The Cascades
The Apennines
The Drakensberg
The Hindu Kush
The Karakoram
The Pamirs
The Tian Shan
The Altai
The Zagros
The Ethiopian Highlands
The Great Dividing Range
""")

add("islands", "geo", "Islands", "island", "An island", """
Greenland
New Guinea
Borneo
Madagascar
Baffin Island
Sumatra
Honshu
Victoria Island
Great Britain
Ellesmere Island
Sulawesi
South Island
Java
North Island
Luzon
Newfoundland
Ireland
Hokkaido
Hispaniola
Sakhalin
Tasmania
Sri Lanka
Cuba
Iceland
Mindanao
Jamaica
Cyprus
Puerto Rico
Sicily
Sardinia
Corsica
Crete
Malta
Bali
Maui
Oahu
Tahiti
Viti Levu
Barbados
Bermuda
Bahamas
Galapagos Islands
Easter Island
Manhattan
Key West
Nantucket
Martha's Vineyard
Catalina Island
Long Island
Staten Island
Alcatraz
Ellis Island
Hawaii
Kauai
Molokai
Lanai
Niihau
Islay
Skye
Orkney
Shetland
Jersey
Guernsey
Isle of Man
Aland Islands
Gotland
Bornholm
Rugen
Mallorca
Ibiza
Menorca
Capri
Elba
Corfu
Rhodes
Santorini
Mykonos
Zanzibar
Mauritius
Seychelles
Maldives
Phuket
Koh Samui
Jeju
Hainan
Langkawi
Palawan
Boracay
Cebu
Komodo
Raja Ampat
Vanuatu
""")

add("landmarks", "geo", "Landmarks", "landmark", "A famous landmark", """
Eiffel Tower
Statue of Liberty
Great Wall of China
Colosseum
Taj Mahal
Machu Picchu
Pyramids of Giza
Big Ben
Tower Bridge
London Eye
Buckingham Palace
Arc de Triomphe
Notre-Dame
Louvre
Sacre-Coeur
Sagrada Familia
Alhambra
Acropolis
Parthenon
Stonehenge
Neuschwanstein Castle
Brandenburg Gate
Berlin Wall
Leaning Tower of Pisa
Duomo
St. Peter's Basilica
Sistine Chapel
Trevi Fountain
Pompeii
Mount Rushmore
Golden Gate Bridge
Hollywood Sign
Empire State Building
Times Square
Central Park
White House
Pentagon
Lincoln Memorial
Washington Monument
Grand Canyon
Niagara Falls
Yellowstone
Yosemite
Space Needle
CN Tower
Christ the Redeemer
Iguazu Falls
Chichen Itza
Teotihuacan
Tulum
Panama Canal
Angkor Wat
Petra
Burj Khalifa
Burj Al Arab
Palm Jumeirah
Sheikh Zayed Mosque
Hagia Sophia
Blue Mosque
Dolmabahce Palace
Red Square
Kremlin
St. Basil's Cathedral
Hermitage Museum
Auschwitz
Anne Frank House
Rijksmuseum
Van Gogh Museum
Tokyo Tower
Tokyo Skytree
Kinkaku-ji
Fushimi Inari
Osaka Castle
Seoul Tower
Gyeongbokgung
Forbidden City
Temple of Heaven
Terracotta Army
Tiananmen Square
Potala Palace
Everest Base Camp
Uluru
Sydney Opera House
Sydney Harbour Bridge
Great Barrier Reef
Milford Sound
Hobbiton
Waitomo Caves
Table Mountain
Victoria Falls
Serengeti
Sahara Desert
Abu Simbel
Luxor Temple
Karnak
Valley of the Kings
Blue Lagoon
Versailles
Mont Saint-Michel
Edinburgh Castle
Giant's Causeway
Cliffs of Moher
Titanic Belfast
Hadrian's Wall
Windsor Castle
Westminster Abbey
The Shard
""")

add("landlocked", "geo", "Landlocked Nations", "landlocked country", "A landlocked country", """
Afghanistan
Armenia
Austria
Azerbaijan
Belarus
Bhutan
Bolivia
Botswana
Burkina Faso
Burundi
Central African Republic
Chad
Czechia
Eswatini
Ethiopia
Hungary
Kazakhstan
Kosovo
Kyrgyzstan
Laos
Lesotho
Liechtenstein
Luxembourg
Malawi
Mali
Moldova
Mongolia
Nepal
Niger
North Macedonia
Paraguay
Rwanda
San Marino
Serbia
Slovakia
South Sudan
Switzerland
Tajikistan
Turkmenistan
Uganda
Uzbekistan
Vatican City
Zambia
Zimbabwe
Andorra
""")

add("deserts", "geo", "Deserts", "desert", "A desert", """
Sahara
Gobi
Mojave
Atacama
Kalahari
Arabian Desert
Sonoran
Great Victoria Desert
Thar
Patagonian Desert
Karakum
Kyzylkum
Taklamakan
Rub' al Khali
Namib
Danakil
Death Valley
Salar de Uyuni
Antarctic Desert
Arctic Desert
Great Basin Desert
Chihuahuan Desert
Painted Desert
Simpson Desert
Tanami Desert
Gibson Desert
Strzelecki Desert
Registan Desert
Dasht-e Kavir
Dasht-e Lut
Negev
Sinai Desert
Libyan Desert
Nubian Desert
Badain Jaran
Tengger Desert
Ordos Desert
Lop Desert
""")

add("history_figures", "hist", "Historical Figures", "historical figure", "A historical figure", """
Cleopatra
Julius Caesar
Alexander the Great
Napoleon
Genghis Khan
Abraham Lincoln
George Washington
Winston Churchill
Adolf Hitler
Mahatma Gandhi
Nelson Mandela
Martin Luther King Jr.
Joan of Arc
Leonardo da Vinci
Michelangelo
William Shakespeare
Christopher Columbus
Ferdinand Magellan
Marco Polo
Vladimir Lenin
Joseph Stalin
Mao Zedong
Fidel Castro
Che Guevara
Simon Bolivar
Attila the Hun
Charlemagne
Suleiman the Magnificent
Ivan the Terrible
Peter the Great
Catherine the Great
Queen Elizabeth I
Queen Victoria
Henry VIII
Thomas Jefferson
Benjamin Franklin
Ulysses S. Grant
Robert E. Lee
Harriet Tubman
Frederick Douglass
Susan B. Anthony
Rosa Parks
Malcolm X
John F. Kennedy
Ronald Reagan
Margaret Thatcher
Charles de Gaulle
Otto von Bismarck
Kaiser Wilhelm II
Tsar Nicholas II
Grigori Rasputin
Karl Marx
Adam Smith
John Locke
Thomas Hobbes
Niccolo Machiavelli
Socrates
Plato
Aristotle
Confucius
Sun Tzu
Hammurabi
Ramses II
Tutankhamun
Nefertiti
Nebuchadnezzar
Cyrus the Great
Darius I
Xerxes
Pericles
Augustus
Marcus Aurelius
Nero
Caligula
Constantine
Justinian
Saladin
Richard the Lionheart
William the Conqueror
Robert the Bruce
William Wallace
Vasco da Gama
Amerigo Vespucci
Hernan Cortes
Francisco Pizarro
James Cook
Roald Amundsen
Robert Falcon Scott
Ernest Shackleton
Neil Armstrong
Yuri Gagarin
Amelia Earhart
Wright Brothers
Thomas Edison
Nikola Tesla
Alexander Graham Bell
Marie Curie
Albert Einstein
Isaac Newton
Charles Darwin
Galileo Galilei
Nicolaus Copernicus
Louis Pasteur
Florence Nightingale
""")

add("empires", "hist", "Empires", "empire", "An empire", """
Roman Empire
British Empire
Mongol Empire
Ottoman Empire
Persian Empire
Greek Empire
Macedonian Empire
Byzantine Empire
Holy Roman Empire
Russian Empire
Austro-Hungarian Empire
Spanish Empire
Portuguese Empire
French Empire
Dutch Empire
Belgian Empire
Japanese Empire
Chinese Empire
Aztec Empire
Inca Empire
Mayan Empire
Mughal Empire
Maurya Empire
Gupta Empire
Delhi Sultanate
Safavid Empire
Abbasid Caliphate
Umayyad Caliphate
Rashidun Caliphate
Achaemenid Empire
Sasanian Empire
Ptolemaic Kingdom
Seleucid Empire
Seljuk Empire
Timurid Empire
Songhai Empire
Mali Empire
Kingdom of Kush
Aksumite Empire
Khmer Empire
Champa
Srivijaya
Majapahit
Tibetan Empire
Zulu Kingdom
Ethiopian Empire
""")

add("wars", "hist", "Wars and Conflicts", "war", "A war", """
World War I
World War II
The American Civil War
The Revolutionary War
The Cold War
The Vietnam War
The Korean War
The War in Afghanistan
The Iraq War
The Gulf War
The Crimean War
The Napoleonic Wars
The Hundred Years' War
The Thirty Years' War
The Seven Years' War
The Peloponnesian War
The Punic Wars
The Trojan War
The Crusades
The Spanish-American War
The Boer War
The Opium Wars
The Russo-Japanese War
The French and Indian War
The War of 1812
The Mexican-American War
The Spanish Civil War
The Russian Civil War
The Chinese Civil War
The Falklands War
The Six-Day War
The Yom Kippur War
The Iran-Iraq War
The Bosnian War
The Kosovo War
The Rwandan Civil War
The Algerian War
The Cuban Revolution
The American Revolution
The War of the Roses
The English Civil War
The Glorious Revolution
The Boxer Rebellion
The Taiping Rebellion
The Sepoy Mutiny
""")

add("inventions", "hist", "Inventions", "invention", "An invention", """
The wheel
The printing press
The light bulb
The telephone
The airplane
The automobile
The internet
The World Wide Web
The computer
The smartphone
Television
Radio
The steam engine
The cotton gin
The telegraph
The transistor
The microchip
Refrigeration
Penicillin
Vaccines
Gunpowder
Paper
Compass
Telescope
Microscope
Steam locomotive
Photography
The typewriter
The sewing machine
The dishwasher
The washing machine
The vacuum cleaner
Air conditioning
The elevator
The escalator
The bicycle
The motorcycle
The helicopter
The submarine
The tank
The atomic bomb
The rocket
Satellite
Global Positioning System
Wi-Fi
Bluetooth
Email
The mouse
Keyboard
The webcam
Social media
The battery
Solar panel
Wind turbine
The telescope
X-ray machine
MRI
Pacemaker
Dialysis
Anesthesia
The zipper
Velcro
Safety pin
Paper clip
Canned food
Pasteurization
Chocolate bar
Bubble gum
Post-it Note
""")

add("ancient_sites", "hist", "Ancient Sites", "ancient site", "An ancient site", """
The Great Pyramid of Giza
Stonehenge
Machu Picchu
Petra
The Colosseum
The Parthenon
Angkor Wat
Chichen Itza
Pompeii
The Acropolis
The Roman Forum
The Pantheon
Hadrian's Wall
The Terracotta Army
The Great Wall of China
Mohenjo-daro
Harappa
Babylon
Ur
Troy
Knossos
Mycenae
Delphi
Olympia
Ephesus
Pergamon
Palmyra
Persepolis
Luxor
Karnak
Abu Simbel
Giza
Saqqara
Dendera
The Valley of the Kings
The Valley of the Queens
Masada
Jericho
Gobekli Tepe
Catalhoyuk
Mohenjo Daro
Tiahuanaco
Nazca Lines
Teotihuacan
Monte Alban
Palenque
Copan
Tikal
Uxmal
Chichen Itza
Cahokia
Mesa Verde
Easter Island
Newgrange
Skara Brae
Avebury
Bagan
Ayutthaya
Borobudur
Prambanan
Sigiriya
Anuradhapura
Polonnaruwa
Great Zimbabwe
Lalibela
Meroe
Carthage
Leptis Magna
Volubilis
Dougga
""")

add("explorers", "hist", "Explorers", "explorer", "An explorer", """
Christopher Columbus
Ferdinand Magellan
Vasco da Gama
Marco Polo
James Cook
Sir Francis Drake
Hernan Cortes
Francisco Pizarro
Amerigo Vespucci
John Cabot
Henry Hudson
Samuel de Champlain
Jacques Cartier
Hernando de Soto
Juan Ponce de Leon
Francisco de Orellana
Bartolomeu Dias
Vasco Nunez de Balboa
Roald Amundsen
Robert Falcon Scott
Ernest Shackleton
Fridtjof Nansen
Matthew Henson
Robert Peary
Richard Byrd
David Livingstone
Henry Morton Stanley
Mungo Park
Ibn Battuta
Zheng He
Leif Erikson
Erik the Red
Sacagawea
Lewis and Clark
John Wesley Powell
Percy Fawcett
Hiram Bingham
Howard Carter
Heinrich Schliemann
Mary Kingsley
Isabella Bird
Gertrude Bell
Freya Stark
Thor Heyerdahl
Jacques Cousteau
Yuri Gagarin
Neil Armstrong
Buzz Aldrin
Edmund Hillary
Tenzing Norgay
""")

add("actors", "celeb", "Actors", "actor", "An actor", """
Tom Hanks
Leonardo DiCaprio
Brad Pitt
Johnny Depp
Robert Downey Jr.
Scarlett Johansson
Meryl Streep
Denzel Washington
Will Smith
Tom Cruise
Morgan Freeman
Samuel L. Jackson
Al Pacino
Robert De Niro
Jack Nicholson
Anthony Hopkins
Cate Blanchett
Jennifer Lawrence
Emma Stone
Natalie Portman
Anne Hathaway
Julia Roberts
Sandra Bullock
Angelina Jolie
Keanu Reeves
Harrison Ford
Dwayne Johnson
Chris Hemsworth
Chris Evans
Ryan Gosling
Ryan Reynolds
Matt Damon
Ben Affleck
George Clooney
Bradley Cooper
Christian Bale
Hugh Jackman
Michael Caine
Ian McKellen
Patrick Stewart
Gary Oldman
Colin Firth
Daniel Craig
Pierce Brosnan
Sean Connery
Roger Moore
Daniel Day-Lewis
Joaquin Phoenix
Heath Ledger
Jared Leto
Jake Gyllenhaal
Mark Ruffalo
Jeremy Renner
Paul Rudd
Benedict Cumberbatch
Martin Freeman
Tom Holland
Andrew Garfield
Tobey Maguire
Zendaya
Timothee Chalamet
Florence Pugh
Margot Robbie
Gal Gadot
Jason Momoa
Henry Cavill
Ben Stiller
Adam Sandler
Jim Carrey
Robin Williams
Eddie Murphy
Mike Myers
Will Ferrell
Steve Carell
Seth Rogen
Jonah Hill
Melissa McCarthy
Tina Fey
Amy Poehler
Kristen Wiig
Bill Murray
Chevy Chase
Dan Aykroyd
John Belushi
Rowan Atkinson
Hugh Grant
Emma Thompson
Judi Dench
Maggie Smith
Helen Mirren
Kate Winslet
Idris Elba
Chiwetel Ejiofor
Lupita Nyong'o
Viola Davis
Octavia Spencer
Regina King
Mahershala Ali
Forest Whitaker
Jamie Foxx
Eddie Redmayne
""")

add("royalty", "celeb", "Royalty", "royal", "A royal", """
Queen Elizabeth II
King Charles III
Princess Diana
Prince William
Kate Middleton
Prince Harry
Meghan Markle
Queen Victoria
King George III
Henry VIII
Elizabeth I
Mary Queen of Scots
Louis XIV
Marie Antoinette
Napoleon
Tsar Nicholas II
Rasputin
Catherine the Great
Peter the Great
Ivan the Terrible
Cleopatra
Nefertiti
Tutankhamun
Ramses II
Genghis Khan
Kublai Khan
Charlemagne
Attila the Hun
Saladin
Suleiman the Magnificent
Shah Jahan
Akbar
Ashoka
Emperor Hirohito
Emperor Meiji
Empress Wu Zetian
Qin Shi Huang
King Tut
King Arthur
Queen Guinevere
King Solomon
Queen of Sheba
King Herod
King David
Pharaoh
Emperor Nero
Emperor Augustus
King Henry V
Richard the Lionheart
""")

add("comedians", "celeb", "Comedians", "comedian", "A comedian", """
Dave Chappelle
Kevin Hart
Chris Rock
Jerry Seinfeld
George Carlin
Robin Williams
Eddie Murphy
John Mulaney
Bo Burnham
Hannah Gadsby
Ricky Gervais
Russell Brand
Jimmy Carr
John Oliver
Stephen Colbert
Jon Stewart
Trevor Noah
Conan O'Brien
Jimmy Fallon
Jimmy Kimmel
Seth Meyers
James Corden
Ellen DeGeneres
Tina Fey
Amy Schumer
Ali Wong
Wanda Sykes
Gabriel Iglesias
Bert Kreischer
Theo Von
Joe Rogan
Bill Burr
Louis C.K.
Patton Oswalt
Hannibal Buress
Eric Andre
Chelsea Handler
Nikki Glaser
Nate Bargatze
Michael McIntyre
Peter Kay
Lee Evans
Billy Connolly
Dawn French
Jennifer Saunders
Rowan Atkinson
Steve Coogan
Sacha Baron Cohen
Borat
Ali G
""")

add("tv_hosts", "celeb", "TV Hosts", "TV host", "A TV host", """
Oprah Winfrey
Ellen DeGeneres
Jimmy Fallon
Jimmy Kimmel
Stephen Colbert
Jon Stewart
Conan O'Brien
Trevor Noah
David Letterman
Jay Leno
Arsenio Hall
Regis Philbin
Kelly Ripa
Ryan Seacrest
Simon Cowell
Gordon Ramsay
Martha Stewart
Rachael Ray
Dr. Phil
Maury Povich
Jerry Springer
Montel Williams
Sally Jessy Raphael
Phil Donahue
Larry King
Barbara Walters
Diane Sawyer
Katie Couric
Anderson Cooper
Wolf Blitzer
Rachel Maddow
Sean Hannity
Tucker Carlson
Bill O'Reilly
Geraldo Rivera
Chris Wallace
Megan Kelly
Gayle King
Hoda Kotb
Savannah Guthrie
Al Roker
Carson Daly
Nick Cannon
Steve Harvey
Drew Barrymore
Dax Shepard
Joe Rogan
Terry Crews
RuPaul
""")
