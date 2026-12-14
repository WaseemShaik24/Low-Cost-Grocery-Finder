package com.senura.smart_grocery_finder.config;

import com.senura.smart_grocery_finder.entity.*;
import com.senura.smart_grocery_finder.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ShopRepository shopRepository;
    private final ItemRepository itemRepository;
    private final StoreProductRepository storeProductRepository;
    private final ReviewRepository reviewRepository;
    private final ShoppingListRepository shoppingListRepository;
    private final ShoppingListItemRepository shoppingListItemRepository;
    private final IndianStateRepository indianStateRepository;
    private final IndianCityRepository indianCityRepository;
    private final SupportedPlatformRepository supportedPlatformRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.enabled:true}")
    private boolean seedEnabled;

    @Override
    @Transactional
    public void run(String... args) {
        if (!seedEnabled) {
            return;
        }
        ensureSupportedPlatforms();
        ensurePanIndiaLocations();

        if (shopRepository.count() > 0 && itemRepository.count() >= 30 && userRepository.count() > 0) {
            log.info("Demo data already present; skipping initialization.");
            return;
        }

        log.info("Initializing Pan-India Low Cost Grocery Finder demonstration data...");

        Role userRole = ensureRole("ROLE_USER");
        Role adminRole = ensureRole("ROLE_ADMIN");

        User admin = ensureUser("Platform Admin", "admin@lowcostgrocery.in", "Admin@123",
                "9840010001", "Bengaluru", Set.of(adminRole, userRole));
        if ("Chennai Admin".equals(admin.getFullName())) {
            admin.setFullName("Platform Admin");
            userRepository.save(admin);
        }
        User priya = ensureUser("Priya Sundaram", "priya@example.com", "Customer@123",
                "9840010002", "Chennai", Set.of(userRole));
        User arjun = ensureUser("Arjun Karthik", "arjun@example.com", "Customer@123",
                "9840010003", "Bengaluru", Set.of(userRole));

        Map<String, Category> categories = ensureCategories();
        List<Shop> stores = ensureDemoStores();
        List<Item> products = ensureProducts(categories);
        ensureStorePrices(stores, products);
        ensureReviews(priya, arjun, stores, products);
        ensureSampleShoppingList(priya, products);

        log.info("Demo data ready: {} stores, {} products, {} price records.",
                shopRepository.count(), itemRepository.count(), storeProductRepository.count());
    }

    private void ensureSupportedPlatforms() {
        if (supportedPlatformRepository.count() > 0) return;
        supportedPlatformRepository.saveAll(List.of(
                new SupportedPlatform("BlinkIt", "Blinkit", false),
                new SupportedPlatform("Zepto", "Zepto", false),
                new SupportedPlatform("Swiggy", "Swiggy Instamart", false),
                new SupportedPlatform("BigBasket", "BigBasket", false),
                new SupportedPlatform("DMart", "DMart Ready", true),
                new SupportedPlatform("JioMart", "JioMart", true),
                new SupportedPlatform("Minutes", "Flipkart Minutes", true)
        ));
    }

    private void ensurePanIndiaLocations() {
        List<String[]> stateDefs = List.of(
                new String[]{"Andhra Pradesh", "AP"}, new String[]{"Arunachal Pradesh", "AR"},
                new String[]{"Assam", "AS"}, new String[]{"Bihar", "BR"},
                new String[]{"Chhattisgarh", "CG"}, new String[]{"Delhi", "DL"},
                new String[]{"Goa", "GA"}, new String[]{"Gujarat", "GJ"},
                new String[]{"Haryana", "HR"}, new String[]{"Himachal Pradesh", "HP"},
                new String[]{"Jammu and Kashmir", "JK"}, new String[]{"Jharkhand", "JH"},
                new String[]{"Karnataka", "KA"}, new String[]{"Kerala", "KL"},
                new String[]{"Ladakh", "LA"}, new String[]{"Madhya Pradesh", "MP"},
                new String[]{"Maharashtra", "MH"}, new String[]{"Manipur", "MN"},
                new String[]{"Meghalaya", "ML"}, new String[]{"Mizoram", "MZ"},
                new String[]{"Nagaland", "NL"}, new String[]{"Odisha", "OD"},
                new String[]{"Puducherry", "PY"}, new String[]{"Punjab", "PB"},
                new String[]{"Rajasthan", "RJ"}, new String[]{"Sikkim", "SK"},
                new String[]{"Tamil Nadu", "TN"}, new String[]{"Telangana", "TS"},
                new String[]{"Tripura", "TR"}, new String[]{"Uttar Pradesh", "UP"},
                new String[]{"Uttarakhand", "UK"}, new String[]{"West Bengal", "WB"},
                new String[]{"Chandigarh", "CH"}, new String[]{"Andaman and Nicobar Islands", "AN"},
                new String[]{"Dadra and Nagar Haveli and Daman and Diu", "DN"}, new String[]{"Lakshadweep", "LD"}
        );
        Map<String, IndianState> states = new HashMap<>();
        for (String[] sd : stateDefs) {
            IndianState st = indianStateRepository.findByNameIgnoreCase(sd[0])
                    .orElseGet(() -> indianStateRepository.save(new IndianState(sd[0], sd[1])));
            states.put(sd[0], st);
        }

        record CitySeed(String state, String city, String pin, double lat, double lon) {}
        List<CitySeed> cities = List.of(
                // Andhra Pradesh (10)
                new CitySeed("Andhra Pradesh", "Visakhapatnam", "530001", 17.6868, 83.2185),
                new CitySeed("Andhra Pradesh", "Vijayawada", "520001", 16.5062, 80.6480),
                new CitySeed("Andhra Pradesh", "Tirupati", "517501", 13.6288, 79.4192),
                new CitySeed("Andhra Pradesh", "Guntur", "522001", 16.3067, 80.4365),
                new CitySeed("Andhra Pradesh", "Nellore", "524001", 14.4426, 79.9865),
                new CitySeed("Andhra Pradesh", "Kurnool", "518001", 15.8281, 78.0373),
                new CitySeed("Andhra Pradesh", "Rajahmundry", "533101", 17.0005, 81.8040),
                new CitySeed("Andhra Pradesh", "Kakinada", "533001", 16.9891, 82.2475),
                new CitySeed("Andhra Pradesh", "Kadapa", "516001", 14.4673, 78.8242),
                new CitySeed("Andhra Pradesh", "Anantapur", "515001", 14.6819, 77.6006),
                // Arunachal Pradesh (3)
                new CitySeed("Arunachal Pradesh", "Itanagar", "791111", 27.0844, 93.6053),
                new CitySeed("Arunachal Pradesh", "Naharlagun", "791110", 27.1047, 93.6915),
                new CitySeed("Arunachal Pradesh", "Pasighat", "791102", 28.0669, 95.3264),
                // Assam (6)
                new CitySeed("Assam", "Guwahati", "781001", 26.1445, 91.7362),
                new CitySeed("Assam", "Silchar", "788001", 24.8333, 92.7789),
                new CitySeed("Assam", "Dibrugarh", "786001", 27.4728, 94.9120),
                new CitySeed("Assam", "Jorhat", "785001", 26.7509, 94.2037),
                new CitySeed("Assam", "Tezpur", "784001", 26.6528, 92.7926),
                new CitySeed("Assam", "Tinsukia", "786125", 27.4886, 95.3558),
                // Bihar (7)
                new CitySeed("Bihar", "Patna", "800001", 25.5941, 85.1376),
                new CitySeed("Bihar", "Gaya", "823001", 24.7914, 85.0002),
                new CitySeed("Bihar", "Bhagalpur", "812001", 25.2425, 86.9842),
                new CitySeed("Bihar", "Muzaffarpur", "842001", 26.1209, 85.3647),
                new CitySeed("Bihar", "Darbhanga", "846004", 26.1542, 85.8918),
                new CitySeed("Bihar", "Purnia", "854301", 25.7771, 87.4753),
                new CitySeed("Bihar", "Ara", "802301", 25.5562, 84.6634),
                // Chhattisgarh (5)
                new CitySeed("Chhattisgarh", "Raipur", "492001", 21.2514, 81.6296),
                new CitySeed("Chhattisgarh", "Bilaspur", "495001", 22.0797, 82.1409),
                new CitySeed("Chhattisgarh", "Bhilai", "490001", 21.1938, 81.3509),
                new CitySeed("Chhattisgarh", "Durg", "491001", 21.1904, 81.2849),
                new CitySeed("Chhattisgarh", "Korba", "495677", 22.3595, 82.7501),
                // Delhi (4)
                new CitySeed("Delhi", "New Delhi", "110001", 28.6139, 77.2090),
                new CitySeed("Delhi", "Dwarka", "110075", 28.5921, 77.0460),
                new CitySeed("Delhi", "Rohini", "110085", 28.7495, 77.0565),
                new CitySeed("Delhi", "Saket", "110017", 28.5246, 77.2066),
                // Goa (4)
                new CitySeed("Goa", "Panaji", "403001", 15.4909, 73.8278),
                new CitySeed("Goa", "Margao", "403601", 15.2832, 73.9862),
                new CitySeed("Goa", "Vasco da Gama", "403802", 15.3982, 73.8113),
                new CitySeed("Goa", "Mapusa", "403507", 15.5915, 73.8090),
                // Gujarat (9)
                new CitySeed("Gujarat", "Ahmedabad", "380001", 23.0225, 72.5714),
                new CitySeed("Gujarat", "Surat", "395001", 21.1702, 72.8311),
                new CitySeed("Gujarat", "Vadodara", "390001", 22.3072, 73.1812),
                new CitySeed("Gujarat", "Rajkot", "360001", 22.3039, 70.8022),
                new CitySeed("Gujarat", "Bhavnagar", "364001", 21.7645, 72.1519),
                new CitySeed("Gujarat", "Jamnagar", "361001", 22.4707, 70.0577),
                new CitySeed("Gujarat", "Gandhinagar", "382010", 23.2156, 72.6369),
                new CitySeed("Gujarat", "Junagadh", "362001", 21.5222, 70.4579),
                new CitySeed("Gujarat", "Anand", "388001", 22.5645, 72.9289),
                // Haryana (7)
                new CitySeed("Haryana", "Gurugram", "122001", 28.4595, 77.0266),
                new CitySeed("Haryana", "Faridabad", "121001", 28.4089, 77.3178),
                new CitySeed("Haryana", "Panchkula", "134109", 30.6942, 76.8606),
                new CitySeed("Haryana", "Ambala", "134003", 30.3782, 76.7767),
                new CitySeed("Haryana", "Panipat", "132103", 29.3909, 76.9635),
                new CitySeed("Haryana", "Karnal", "132001", 29.6857, 76.9905),
                new CitySeed("Haryana", "Hisar", "125001", 29.1492, 75.7217),
                // Himachal Pradesh (4)
                new CitySeed("Himachal Pradesh", "Shimla", "171001", 31.1048, 77.1734),
                new CitySeed("Himachal Pradesh", "Dharamshala", "176215", 32.2190, 76.3234),
                new CitySeed("Himachal Pradesh", "Solan", "173212", 30.9045, 77.0967),
                new CitySeed("Himachal Pradesh", "Mandi", "175001", 31.7087, 76.9320),
                // Jammu and Kashmir (3)
                new CitySeed("Jammu and Kashmir", "Srinagar", "190001", 34.0837, 74.7973),
                new CitySeed("Jammu and Kashmir", "Jammu", "180001", 32.7266, 74.8570),
                new CitySeed("Jammu and Kashmir", "Anantnag", "192101", 33.7311, 75.1487),
                // Jharkhand (5)
                new CitySeed("Jharkhand", "Ranchi", "834001", 23.3441, 85.3096),
                new CitySeed("Jharkhand", "Jamshedpur", "831001", 22.8046, 86.2029),
                new CitySeed("Jharkhand", "Dhanbad", "826001", 23.7957, 86.4304),
                new CitySeed("Jharkhand", "Bokaro", "827001", 23.6693, 86.1511),
                new CitySeed("Jharkhand", "Hazaribagh", "825301", 23.9925, 85.3637),
                // Karnataka (10)
                new CitySeed("Karnataka", "Bengaluru", "560001", 12.9716, 77.5946),
                new CitySeed("Karnataka", "Mysuru", "570001", 12.2958, 76.6394),
                new CitySeed("Karnataka", "Mangaluru", "575001", 12.9141, 74.8560),
                new CitySeed("Karnataka", "Hubballi", "580020", 15.3647, 75.1240),
                new CitySeed("Karnataka", "Belagavi", "590001", 15.8497, 74.4977),
                new CitySeed("Karnataka", "Kalaburagi", "585101", 17.3297, 76.8343),
                new CitySeed("Karnataka", "Davanagere", "577001", 14.4644, 75.9218),
                new CitySeed("Karnataka", "Ballari", "583101", 15.1394, 76.9214),
                new CitySeed("Karnataka", "Shivamogga", "577201", 13.9299, 75.5681),
                new CitySeed("Karnataka", "Udupi", "576101", 13.3409, 74.7421),
                // Kerala (11)
                new CitySeed("Kerala", "Thiruvananthapuram", "695001", 8.5241, 76.9366),
                new CitySeed("Kerala", "Kochi", "682001", 9.9312, 76.2673),
                new CitySeed("Kerala", "Kozhikode", "673001", 11.2588, 75.7804),
                new CitySeed("Kerala", "Thrissur", "680001", 10.5276, 76.2144),
                new CitySeed("Kerala", "Kollam", "691001", 8.8932, 76.6141),
                new CitySeed("Kerala", "Kannur", "670001", 11.8745, 75.3704),
                new CitySeed("Kerala", "Palakkad", "678001", 10.7867, 76.6548),
                new CitySeed("Kerala", "Alappuzha", "688001", 9.4981, 76.3388),
                new CitySeed("Kerala", "Kottayam", "686001", 9.5916, 76.5222),
                new CitySeed("Kerala", "Malappuram", "676505", 11.0510, 76.0711),
                new CitySeed("Kerala", "Kasaragod", "671121", 12.4996, 74.9869),
                // Ladakh (2)
                new CitySeed("Ladakh", "Leh", "194101", 34.1526, 77.5771),
                new CitySeed("Ladakh", "Kargil", "194103", 34.5539, 76.1349),
                // Madhya Pradesh (8)
                new CitySeed("Madhya Pradesh", "Indore", "452001", 22.7196, 75.8577),
                new CitySeed("Madhya Pradesh", "Bhopal", "462001", 23.2599, 77.4126),
                new CitySeed("Madhya Pradesh", "Jabalpur", "482001", 23.1815, 79.9864),
                new CitySeed("Madhya Pradesh", "Gwalior", "474001", 26.2183, 78.1828),
                new CitySeed("Madhya Pradesh", "Ujjain", "456001", 23.1765, 75.7885),
                new CitySeed("Madhya Pradesh", "Sagar", "470002", 23.8388, 78.7378),
                new CitySeed("Madhya Pradesh", "Rewa", "486001", 24.5362, 81.3037),
                new CitySeed("Madhya Pradesh", "Satna", "485001", 24.6005, 80.8322),
                // Maharashtra (12)
                new CitySeed("Maharashtra", "Mumbai", "400001", 18.9388, 72.8354),
                new CitySeed("Maharashtra", "Pune", "411001", 18.5204, 73.8567),
                new CitySeed("Maharashtra", "Nagpur", "440001", 21.1458, 79.0882),
                new CitySeed("Maharashtra", "Nashik", "422001", 19.9975, 73.7898),
                new CitySeed("Maharashtra", "Thane", "400601", 19.2183, 72.9781),
                new CitySeed("Maharashtra", "Navi Mumbai", "400703", 19.0330, 73.0297),
                new CitySeed("Maharashtra", "Aurangabad", "431001", 19.8762, 75.3433),
                new CitySeed("Maharashtra", "Solapur", "413001", 17.6599, 75.9064),
                new CitySeed("Maharashtra", "Kolhapur", "416001", 16.7050, 74.2433),
                new CitySeed("Maharashtra", "Amravati", "444601", 20.9374, 77.7796),
                new CitySeed("Maharashtra", "Sangli", "416416", 16.8524, 74.5815),
                new CitySeed("Maharashtra", "Jalgaon", "425001", 21.0077, 75.5626),
                // Manipur, Meghalaya, Mizoram, Nagaland
                new CitySeed("Manipur", "Imphal", "795001", 24.8170, 93.9368),
                new CitySeed("Meghalaya", "Shillong", "793001", 25.5788, 91.8933),
                new CitySeed("Meghalaya", "Tura", "794001", 25.5142, 90.2032),
                new CitySeed("Mizoram", "Aizawl", "796001", 23.7271, 92.7176),
                new CitySeed("Nagaland", "Kohima", "797001", 25.6751, 94.1086),
                new CitySeed("Nagaland", "Dimapur", "797112", 25.9091, 93.7266),
                // Odisha (6)
                new CitySeed("Odisha", "Bhubaneswar", "751001", 20.2961, 85.8245),
                new CitySeed("Odisha", "Cuttack", "753001", 20.4625, 85.8830),
                new CitySeed("Odisha", "Rourkela", "769001", 22.2604, 84.8536),
                new CitySeed("Odisha", "Sambalpur", "768001", 21.4669, 83.9812),
                new CitySeed("Odisha", "Puri", "752001", 19.8135, 85.8312),
                new CitySeed("Odisha", "Berhampur", "760001", 19.3150, 84.7941),
                // Puducherry (2)
                new CitySeed("Puducherry", "Puducherry", "605001", 11.9416, 79.8083),
                new CitySeed("Puducherry", "Karaikal", "609602", 10.9254, 79.8380),
                // Punjab (6)
                new CitySeed("Punjab", "Ludhiana", "141001", 30.9010, 75.8573),
                new CitySeed("Punjab", "Amritsar", "143001", 31.6340, 74.8723),
                new CitySeed("Punjab", "Jalandhar", "144001", 31.3260, 75.5762),
                new CitySeed("Punjab", "Patiala", "147001", 30.3398, 76.3869),
                new CitySeed("Punjab", "Bathinda", "151001", 30.2110, 74.9455),
                new CitySeed("Punjab", "Mohali", "160055", 30.7046, 76.7179),
                // Rajasthan (8)
                new CitySeed("Rajasthan", "Jaipur", "302001", 26.9124, 75.7873),
                new CitySeed("Rajasthan", "Jodhpur", "342001", 26.2389, 73.0243),
                new CitySeed("Rajasthan", "Udaipur", "313001", 24.5854, 73.7125),
                new CitySeed("Rajasthan", "Kota", "324001", 25.2138, 75.8648),
                new CitySeed("Rajasthan", "Ajmer", "305001", 26.4499, 74.6399),
                new CitySeed("Rajasthan", "Bikaner", "334001", 28.0229, 73.3119),
                new CitySeed("Rajasthan", "Alwar", "301001", 27.5530, 76.6346),
                new CitySeed("Rajasthan", "Bhilwara", "311001", 25.3407, 74.6313),
                // Sikkim
                new CitySeed("Sikkim", "Gangtok", "737101", 27.3314, 88.6138),
                // Tamil Nadu (12)
                new CitySeed("Tamil Nadu", "Chennai", "600017", 13.0418, 80.2341),
                new CitySeed("Tamil Nadu", "Coimbatore", "641001", 11.0168, 76.9558),
                new CitySeed("Tamil Nadu", "Madurai", "625001", 9.9252, 78.1198),
                new CitySeed("Tamil Nadu", "Tiruchirappalli", "620001", 10.7905, 78.7047),
                new CitySeed("Tamil Nadu", "Salem", "636001", 11.6643, 78.1460),
                new CitySeed("Tamil Nadu", "Tirunelveli", "627001", 8.7139, 77.7567),
                new CitySeed("Tamil Nadu", "Erode", "638001", 11.3410, 77.7172),
                new CitySeed("Tamil Nadu", "Vellore", "632001", 12.9165, 79.1325),
                new CitySeed("Tamil Nadu", "Thoothukudi", "628001", 8.7642, 78.1348),
                new CitySeed("Tamil Nadu", "Thanjavur", "613001", 10.7870, 79.1378),
                new CitySeed("Tamil Nadu", "Dindigul", "624001", 10.3624, 77.9695),
                new CitySeed("Tamil Nadu", "Hosur", "635109", 12.7409, 77.8253),
                // Telangana (5)
                new CitySeed("Telangana", "Hyderabad", "500001", 17.3850, 78.4867),
                new CitySeed("Telangana", "Warangal", "506001", 17.9689, 79.5941),
                new CitySeed("Telangana", "Nizamabad", "503001", 18.6725, 78.0941),
                new CitySeed("Telangana", "Khammam", "507001", 17.2473, 80.1514),
                new CitySeed("Telangana", "Karimnagar", "505001", 18.4386, 79.1288),
                // Tripura
                new CitySeed("Tripura", "Agartala", "799001", 23.8315, 91.2868),
                // Uttar Pradesh (12)
                new CitySeed("Uttar Pradesh", "Lucknow", "226001", 26.8467, 80.9462),
                new CitySeed("Uttar Pradesh", "Noida", "201301", 28.5355, 77.3910),
                new CitySeed("Uttar Pradesh", "Kanpur", "208001", 26.4499, 80.3319),
                new CitySeed("Uttar Pradesh", "Varanasi", "221001", 25.3176, 82.9739),
                new CitySeed("Uttar Pradesh", "Agra", "282001", 27.1767, 78.0081),
                new CitySeed("Uttar Pradesh", "Ghaziabad", "201001", 28.6692, 77.4538),
                new CitySeed("Uttar Pradesh", "Prayagraj", "211001", 25.4358, 81.8463),
                new CitySeed("Uttar Pradesh", "Meerut", "250001", 28.9845, 77.7064),
                new CitySeed("Uttar Pradesh", "Bareilly", "243001", 28.3670, 79.4304),
                new CitySeed("Uttar Pradesh", "Aligarh", "202001", 27.8974, 78.0880),
                new CitySeed("Uttar Pradesh", "Gorakhpur", "273001", 26.7606, 83.3732),
                new CitySeed("Uttar Pradesh", "Jhansi", "284001", 25.4484, 78.5685),
                // Uttarakhand (4)
                new CitySeed("Uttarakhand", "Dehradun", "248001", 30.3165, 78.0322),
                new CitySeed("Uttarakhand", "Haridwar", "249401", 29.9457, 78.1642),
                new CitySeed("Uttarakhand", "Haldwani", "263139", 29.2183, 79.5130),
                new CitySeed("Uttarakhand", "Roorkee", "247667", 29.8543, 77.8880),
                // West Bengal (7)
                new CitySeed("West Bengal", "Kolkata", "700001", 22.5726, 88.3639),
                new CitySeed("West Bengal", "Howrah", "711101", 22.5958, 88.2636),
                new CitySeed("West Bengal", "Siliguri", "734001", 26.7271, 88.3953),
                new CitySeed("West Bengal", "Durgapur", "713201", 23.5204, 87.3119),
                new CitySeed("West Bengal", "Asansol", "713301", 23.6739, 86.9524),
                new CitySeed("West Bengal", "Kharagpur", "721301", 22.3460, 87.2320),
                new CitySeed("West Bengal", "Bardhaman", "713101", 23.2324, 87.8615),
                // Union Territories
                new CitySeed("Chandigarh", "Chandigarh", "160001", 30.7333, 76.7794),
                new CitySeed("Andaman and Nicobar Islands", "Port Blair", "744101", 11.6234, 92.7265),
                new CitySeed("Dadra and Nagar Haveli and Daman and Diu", "Daman", "396210", 20.3974, 72.8328),
                new CitySeed("Dadra and Nagar Haveli and Daman and Diu", "Silvassa", "396230", 20.2763, 73.0083),
                new CitySeed("Lakshadweep", "Kavaratti", "682555", 10.5593, 72.6358)
        );
        for (CitySeed cs : cities) {
            IndianState st = states.get(cs.state());
            if (st != null && indianCityRepository.findByNameIgnoreCase(cs.city()).isEmpty()) {
                indianCityRepository.save(new IndianCity(st, cs.city(), cs.pin(), cs.lat(), cs.lon()));
            }
        }
    }

    private Role ensureRole(String name) {
        return roleRepository.findByName(name).orElseGet(() -> roleRepository.save(new Role(name)));
    }

    private User ensureUser(String fullName, String email, String rawPassword,
                            String phone, String locality, Set<Role> roles) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User u = new User();
            u.setFullName(fullName);
            u.setEmail(email);
            u.setPassword(passwordEncoder.encode(rawPassword));
            u.setPhone(phone);
            u.setPreferredLocality(locality);
            u.setActive(true);
            u.setRoles(new HashSet<>(roles));
            return userRepository.save(u);
        });
    }

    private Map<String, Category> ensureCategories() {
        List<String[]> defs = List.of(
                new String[]{"Fruits and Vegetables", "fruits-and-vegetables", "Fresh farm produce, greens, and seasonal fruits", "bi-apple", "1"},
                new String[]{"Dairy Products", "dairy-products", "Milk, curd, butter, paneer, and cheese", "bi-cup-straw", "2"},
                new String[]{"Rice and Grains", "rice-and-grains", "Ponni rice, basmati, atta, millets, and pulses", "bi-basket", "3"},
                new String[]{"Snacks", "snacks", "Biscuits, namkeen, chips, and tea-time snacks", "bi-cookie", "4"},
                new String[]{"Beverages", "beverages", "Filter coffee, tea, juices, and health drinks", "bi-cup-hot", "5"},
                new String[]{"Cooking Essentials", "cooking-essentials", "Cooking oils, spices, masala, salt, and sugar", "bi-fire", "6"},
                new String[]{"Personal Care", "personal-care", "Soaps, shampoos, toothpaste, and hygiene essentials", "bi-heart-pulse", "7"},
                new String[]{"Household Essentials", "household-essentials", "Detergents, dishwash, cleaners, and home supplies", "bi-house-check", "8"}
        );
        Map<String, Category> map = new LinkedHashMap<>();
        for (String[] d : defs) {
            Category c = categoryRepository.findBySlugIgnoreCase(d[1]).orElseGet(() -> {
                Category nc = new Category();
                nc.setName(d[0]);
                nc.setSlug(d[1]);
                nc.setDescription(d[2]);
                nc.setIcon(d[3]);
                nc.setDisplayOrder(Integer.parseInt(d[4]));
                return categoryRepository.save(nc);
            });
            map.put(d[0], c);
        }
        return map;
    }

    private List<Shop> ensureDemoStores() {
        record StoreSeed(String name, String locality, String address, String pin,
                         double lat, double lng, double x, double y, String phone, String hours) {}

        List<StoreSeed> seeds = List.of(
                new StoreSeed("Saravana Value Mart - T. Nagar", "T. Nagar", "45 Usman Road, T. Nagar", "600017", 13.0418, 80.2341, 52, 58, "044-24341101", "7:00 AM - 10:30 PM"),
                new StoreSeed("Kovai Pazhamudir - Velachery", "Velachery", "100 Feet Bypass Road, Velachery", "600042", 12.9815, 80.2180, 48, 30, "044-22431102", "6:30 AM - 10:00 PM"),
                new StoreSeed("Nilgiris Fresh - Adyar", "Adyar", "22 Sardar Patel Road, Adyar", "600020", 13.0012, 80.2565, 68, 40, "044-24411103", "7:00 AM - 10:00 PM"),
                new StoreSeed("Grace Supermarket - Anna Nagar", "Anna Nagar", "2nd Avenue, Anna Nagar East", "600102", 13.0850, 80.2101, 40, 82, "044-26211104", "7:00 AM - 10:30 PM"),
                new StoreSeed("Tambaram Budget Bazaar", "Tambaram", "14 GST Road, West Tambaram", "600045", 12.9249, 80.1000, 18, 12, "044-22261105", "7:00 AM - 9:30 PM"),
                new StoreSeed("Porur Smart Grocers", "Porur", "Mount Poonamallee High Rd, Porur", "600116", 13.0382, 80.1565, 22, 56, "044-24761106", "7:30 AM - 10:00 PM"),
                new StoreSeed("Guindy Wholesale Depot", "Guindy", "33 Anna Salai, Guindy", "600032", 13.0067, 80.2206, 44, 42, "044-22321107", "8:00 AM - 9:30 PM"),
                new StoreSeed("Chromepet Daily Needs", "Chromepet", "88 Station Road, Chromepet", "600044", 12.9516, 80.1462, 26, 20, "044-22381108", "7:00 AM - 10:00 PM"),
                new StoreSeed("Perungudi Savings Hub", "Perungudi", "19 Rajiv Gandhi Salai, Perungudi", "600096", 12.9654, 80.2461, 66, 26, "044-24961109", "7:00 AM - 10:30 PM"),
                new StoreSeed("OMR Hyper Value", "OMR", "105 Sholinganallur OMR, Chennai", "600119", 12.9010, 80.2279, 62, 10, "044-24501110", "7:30 AM - 11:00 PM")
        );

        List<Shop> saved = new ArrayList<>();
        for (StoreSeed s : seeds) {
            Shop shop = shopRepository.findByNameIgnoreCase(s.name()).orElseGet(() -> {
                Shop ns = new Shop();
                ns.setName(s.name());
                ns.setLocality(s.locality());
                ns.setAddress(s.address());
                ns.setCity("Chennai");
                ns.setState("Tamil Nadu");
                ns.setPostalCode(s.pin());
                ns.setLatitude(s.lat());
                ns.setLongitude(s.lng());
                ns.setXCoordinate(s.x());
                ns.setYCoordinate(s.y());
                ns.setContactPhone(s.phone());
                ns.setContactEmail("support@" + s.locality().toLowerCase().replaceAll("[^a-z]", "") + "mart.in");
                ns.setImageUrl("/images/store-default.svg");
                ns.setOpeningHours(s.hours());
                ns.setActive(true);
                return shopRepository.save(ns);
            });
            saved.add(shop);
        }
        return saved;
    }

    private List<Item> ensureProducts(Map<String, Category> cats) {
        record ProdSeed(String name, String brand, String unit, String cat, String img, String desc, double baseMrp) {}

        List<ProdSeed> seeds = List.of(
                // Fruits and Vegetables (4)
                new ProdSeed("Fresh Farm Tomatoes", "Farm Fresh", "1 kg", "Fruits and Vegetables", "/images/cat-produce.svg", "Ripe red country tomatoes sourced fresh daily.", 48),
                new ProdSeed("Big Onions (Bellary)", "Farm Fresh", "1 kg", "Fruits and Vegetables", "/images/cat-produce.svg", "Crisp, medium-sized red onions ideal for daily Indian cooking.", 52),
                new ProdSeed("Ooty Potatoes", "Nilgiri Farms", "1 kg", "Fruits and Vegetables", "/images/cat-produce.svg", "Fresh hill-grown potatoes, clean and low-moisture.", 45),
                new ProdSeed("Yelakki Bananas", "Cauvery Farms", "1 dozen", "Fruits and Vegetables", "/images/cat-produce.svg", "Sweet small Yelakki bananas, naturally ripened.", 75),

                // Dairy Products (4)
                new ProdSeed("Aavin Green Magic Milk", "Aavin", "500 ml", "Dairy Products", "/images/cat-dairy.svg", "Standardized toned milk (4.5% fat) fresh from Tamil Nadu dairy.", 27),
                new ProdSeed("Amul Pasteurised Butter", "Amul", "500 g", "Dairy Products", "/images/cat-dairy.svg", "Rich creamy salted butter for toast and cooking.", 285),
                new ProdSeed("Hatsun Fresh Curd", "Hatsun", "500 g", "Dairy Products", "/images/cat-dairy.svg", "Thick, creamy set curd in a hygienic pouch.", 42),
                new ProdSeed("Milky Mist Fresh Paneer", "Milky Mist", "200 g", "Dairy Products", "/images/cat-dairy.svg", "Soft malai paneer cubes vacuum packed for freshness.", 110),

                // Rice and Grains (5)
                new ProdSeed("Aashirvaad Shudh Chakki Atta", "Aashirvaad", "5 kg", "Rice and Grains", "/images/cat-grains.svg", "100% whole wheat chakki atta for soft rotis and chapatis.", 295),
                new ProdSeed("India Gate Basmati Rice", "India Gate", "5 kg", "Rice and Grains", "/images/cat-grains.svg", "Aged long-grain basmati rice for biriyani and pulao.", 560),
                new ProdSeed("Ponni Boiled Rice", "Udhayam", "5 kg", "Rice and Grains", "/images/cat-grains.svg", "Traditional Tamil Nadu Ponni boiled rice, soft and fluffy.", 340),
                new ProdSeed("Udhayam Toor Dal", "Udhayam", "1 kg", "Rice and Grains", "/images/cat-grains.svg", "Unpolished protein-rich toor dal for sambar and rasam.", 175),
                new ProdSeed("Idhayam Idli Rice", "Idhayam", "5 kg", "Rice and Grains", "/images/cat-grains.svg", "Parboiled short-grain rice for soft idlis and crispy dosas.", 310),

                // Snacks (4)
                new ProdSeed("Britannia Good Day Cashew", "Britannia", "200 g", "Snacks", "/images/cat-snacks.svg", "Crunchy butter cookies loaded with roasted cashews.", 45),
                new ProdSeed("Lay's Classic Salted Chips", "Lay's", "90 g", "Snacks", "/images/cat-snacks.svg", "Crispy golden potato chips lightly seasoned with salt.", 40),
                new ProdSeed("Haldiram's Aloo Bhujia", "Haldiram's", "400 g", "Snacks", "/images/cat-snacks.svg", "Spiced potato and gram flour sev snack.", 115),
                new ProdSeed("Sunfeast Dark Fantasy Choco", "Sunfeast", "300 g", "Snacks", "/images/cat-snacks.svg", "Molten chocolate-filled premium cookie pack.", 140),

                // Beverages (4)
                new ProdSeed("Bru Instant Coffee", "Bru", "200 g", "Beverages", "/images/cat-beverages.svg", "Rich coffee-chicory blend for aromatic South Indian coffee.", 410),
                new ProdSeed("Narasu's Udhayam Filter Coffee", "Narasu's", "500 g", "Beverages", "/images/cat-beverages.svg", "Authentic roasted peaberry filter coffee powder (80:20).", 265),
                new ProdSeed("Tata Tea Gold", "Tata Tea", "500 g", "Beverages", "/images/cat-beverages.svg", "Assam CTC tea blended with 15% gently rolled long leaves.", 290),
                new ProdSeed("Tropicana 100% Orange Juice", "Tropicana", "1 L", "Beverages", "/images/cat-beverages.svg", "No added sugar 100% orange fruit juice.", 135),

                // Cooking Essentials (5)
                new ProdSeed("Fortune Sunlite Sunflower Oil", "Fortune", "1 L", "Cooking Essentials", "/images/cat-cooking.svg", "Light, vitamin-enriched refined sunflower cooking oil.", 155),
                new ProdSeed("Idhayam Gingelly Oil", "Idhayam", "1 L", "Cooking Essentials", "/images/cat-cooking.svg", "Pure cold-pressed sesame oil for South Indian cuisine.", 360),
                new ProdSeed("Tata Iodised Salt", "Tata", "1 kg", "Cooking Essentials", "/images/cat-cooking.svg", "Vacuum-evaporated pure iodised cooking salt.", 28),
                new ProdSeed("Aachi Sambar Powder", "Aachi", "200 g", "Cooking Essentials", "/images/cat-cooking.svg", "Traditional Madras sambar masala blend.", 78),
                new ProdSeed("Parry's Pure Refined Sugar", "EID Parry", "1 kg", "Cooking Essentials", "/images/cat-cooking.svg", "Sulphur-free sparkling white crystal sugar.", 56),

                // Personal Care (3)
                new ProdSeed("Colgate Strong Teeth Paste", "Colgate", "200 g", "Personal Care", "/images/cat-personal.svg", "Calcium-boost anticavity toothpaste for family protection.", 130),
                new ProdSeed("Dove Cream Beauty Bathing Bar", "Dove", "3 x 100 g", "Personal Care", "/images/cat-personal.svg", "1/4 moisturising cream gentle cleansing soap multipack.", 195),
                new ProdSeed("Clinic Plus Strong & Long Shampoo", "Clinic Plus", "340 ml", "Personal Care", "/images/cat-personal.svg", "Milk protein nourishing shampoo for daily hair care.", 240),

                // Household Essentials (3)
                new ProdSeed("Surf Excel Matic Top Load", "Surf Excel", "2 kg", "Household Essentials", "/images/cat-household.svg", "Low-foam machine detergent powder for tough stain removal.", 450),
                new ProdSeed("Vim Dishwash Gel Lemon", "Vim", "750 ml", "Household Essentials", "/images/cat-household.svg", "Concentrated lemon power dishwashing liquid.", 185),
                new ProdSeed("Lizol Disinfectant Surface Cleaner", "Lizol", "1 L", "Household Essentials", "/images/cat-household.svg", "Citrus floor cleaner killing 99.9% germs.", 215)
        );

        List<Item> saved = new ArrayList<>();
        for (ProdSeed p : seeds) {
            Item item = itemRepository.findByNameIgnoreCase(p.name()).orElseGet(() -> {
                Item ni = new Item();
                ni.setName(p.name());
                ni.setBrand(p.brand());
                ni.setUnitSize(p.unit());
                ni.setCategory(cats.get(p.cat()));
                ni.setImageUrl(p.img());
                ni.setDescription(p.desc());
                ni.setAvailable(true);
                return itemRepository.save(ni);
            });
            saved.add(item);
        }
        return saved;
    }

    private void ensureStorePrices(List<Shop> stores, List<Item> products) {
        if (storeProductRepository.count() > 0) return;

        // Deterministic store price factors so comparisons are realistic and repeatable
        // e.g. Guindy Wholesale Depot and Tambaram Budget Bazaar tend to be cheaper; Nilgiris Adyar slightly higher
        double[] storeFactors = {0.91, 0.93, 0.99, 0.94, 0.88, 0.95, 0.87, 0.92, 0.90, 0.96};
        Map<String, Double> baseMrps = Map.ofEntries(
                Map.entry("Fresh Farm Tomatoes", 48.0),
                Map.entry("Big Onions (Bellary)", 52.0),
                Map.entry("Ooty Potatoes", 45.0),
                Map.entry("Yelakki Bananas", 75.0),
                Map.entry("Aavin Green Magic Milk", 27.0),
                Map.entry("Amul Pasteurised Butter", 285.0),
                Map.entry("Hatsun Fresh Curd", 42.0),
                Map.entry("Milky Mist Fresh Paneer", 110.0),
                Map.entry("Aashirvaad Shudh Chakki Atta", 295.0),
                Map.entry("India Gate Basmati Rice", 560.0),
                Map.entry("Ponni Boiled Rice", 340.0),
                Map.entry("Udhayam Toor Dal", 175.0),
                Map.entry("Idhayam Idli Rice", 310.0),
                Map.entry("Britannia Good Day Cashew", 45.0),
                Map.entry("Lay's Classic Salted Chips", 40.0),
                Map.entry("Haldiram's Aloo Bhujia", 115.0),
                Map.entry("Sunfeast Dark Fantasy Choco", 140.0),
                Map.entry("Bru Instant Coffee", 410.0),
                Map.entry("Narasu's Udhayam Filter Coffee", 265.0),
                Map.entry("Tata Tea Gold", 290.0),
                Map.entry("Tropicana 100% Orange Juice", 135.0),
                Map.entry("Fortune Sunlite Sunflower Oil", 155.0),
                Map.entry("Idhayam Gingelly Oil", 360.0),
                Map.entry("Tata Iodised Salt", 28.0),
                Map.entry("Aachi Sambar Powder", 78.0),
                Map.entry("Parry's Pure Refined Sugar", 56.0),
                Map.entry("Colgate Strong Teeth Paste", 130.0),
                Map.entry("Dove Cream Beauty Bathing Bar", 195.0),
                Map.entry("Clinic Plus Strong & Long Shampoo", 240.0),
                Map.entry("Surf Excel Matic Top Load", 450.0),
                Map.entry("Vim Dishwash Gel Lemon", 185.0),
                Map.entry("Lizol Disinfectant Surface Cleaner", 215.0)
        );

        for (int pIdx = 0; pIdx < products.size(); pIdx++) {
            Item product = products.get(pIdx);
            double mrpVal = baseMrps.getOrDefault(product.getName(), 100.0);
            BigDecimal mrp = BigDecimal.valueOf(mrpVal).setScale(2, RoundingMode.HALF_UP);

            for (int sIdx = 0; sIdx < stores.size(); sIdx++) {
                // Make most stores carry most products (80% coverage, 100% for top staples)
                if (pIdx >= 10 && (pIdx + sIdx) % 5 == 0) {
                    continue;
                }
                Shop store = stores.get(sIdx);
                // Slight per-product variance so no single store is always cheapest for every single item
                double variance = ((pIdx * 7 + sIdx * 3) % 7 - 3) * 0.015;
                double factor = Math.max(0.80, Math.min(1.0, storeFactors[sIdx % storeFactors.length] + variance));
                BigDecimal price = BigDecimal.valueOf(Math.round(mrpVal * factor)).setScale(2, RoundingMode.HALF_UP);

                StoreProduct sp = new StoreProduct();
                sp.setStore(store);
                sp.setProduct(product);
                sp.setPrice(price);
                sp.setMrp(mrp);
                sp.setInStock(true);
                sp.setStockQuantity(25 + ((pIdx + sIdx) * 5) % 60);
                storeProductRepository.save(sp);

                store.getItems().add(product);
            }
        }
        shopRepository.saveAll(stores);
    }

    private void ensureReviews(User priya, User arjun, List<Shop> stores, List<Item> products) {
        if (reviewRepository.count() > 0) return;

        // Store reviews
        saveStoreReview(priya, stores.get(0), 5, "Great T. Nagar bulk discounts", "Consistent savings on rice, atta, and cooking oil. Staff is helpful even on weekends.");
        saveStoreReview(arjun, stores.get(0), 4, "Crowded evenings, best prices", "Go before 11 AM to avoid queues. Prices are noticeably lower than MRP.");
        saveStoreReview(priya, stores.get(1), 5, "Best fresh vegetables in Velachery", "Tomatoes, onions, and bananas are super fresh every morning.");
        saveStoreReview(arjun, stores.get(3), 4, "Clean aisles in Anna Nagar", "Well-organized store with good stock of dairy and beverages.");
        saveStoreReview(priya, stores.get(4), 5, "Lowest prices in Tambaram", "Saved over ₹180 on my monthly ration list compared to nearby stores.");
        saveStoreReview(arjun, stores.get(6), 4, "Wholesale rates in Guindy", "Unbeatable prices on 5 kg rice and atta packs.");

        // Product reviews
        if (products.size() >= 10) {
            saveProductReview(priya, products.get(8), 5, "Soft rotis every time", "Aashirvaad 5 kg pack is always fresh and cheapest at Tambaram Budget Bazaar.");
            saveProductReview(arjun, products.get(8), 4, "Good quality atta", "Consistent quality, worth comparing prices before buying.");
            saveProductReview(priya, products.get(9), 5, "Fragrant long grains", "India Gate Basmati cooks cleanly without sticking.");
            saveProductReview(arjun, products.get(21), 5, "Light sunflower oil", "Fortune 1 L pouch had ₹20 difference across Chennai stores!");
            saveProductReview(priya, products.get(4), 5, "Daily staple", "Fresh Aavin Green Magic milk available every morning.");
        }
    }

    private void saveStoreReview(User user, Shop store, int rating, String title, String comment) {
        Review r = new Review();
        r.setUser(user);
        r.setStore(store);
        r.setRating(rating);
        r.setTitle(title);
        r.setComment(comment);
        reviewRepository.save(r);

        List<Review> list = reviewRepository.findByStoreIdOrderByCreatedAtDesc(store.getId());
        store.setReviewCount(list.size());
        store.setRating(BigDecimal.valueOf(list.stream().mapToInt(Review::getRating).average().orElse(0.0))
                .setScale(1, RoundingMode.HALF_UP).doubleValue());
        shopRepository.save(store);
    }

    private void saveProductReview(User user, Item product, int rating, String title, String comment) {
        Review r = new Review();
        r.setUser(user);
        r.setProduct(product);
        r.setRating(rating);
        r.setTitle(title);
        r.setComment(comment);
        reviewRepository.save(r);

        List<Review> list = reviewRepository.findByProductIdOrderByCreatedAtDesc(product.getId());
        product.setReviewCount(list.size());
        product.setAverageRating(BigDecimal.valueOf(list.stream().mapToInt(Review::getRating).average().orElse(0.0))
                .setScale(1, RoundingMode.HALF_UP).doubleValue());
        itemRepository.save(product);
    }

    private void ensureSampleShoppingList(User priya, List<Item> products) {
        if (shoppingListRepository.findByUserId(priya.getId()).isPresent() || products.size() < 10) {
            return;
        }
        ShoppingList list = new ShoppingList();
        list.setUser(priya);
        list.setName("Weekly Grocery Essentials");
        list = shoppingListRepository.save(list);

        int[] sampleIndices = {0, 4, 8, 21, 23};
        for (int idx : sampleIndices) {
            if (idx < products.size()) {
                ShoppingListItem item = new ShoppingListItem();
                item.setShoppingList(list);
                item.setProduct(products.get(idx));
                item.setQuantity(idx == 4 ? 2 : 1);
                shoppingListItemRepository.save(item);
            }
        }
    }
}
