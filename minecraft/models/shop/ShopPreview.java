import ro.nibiru.core.gen.resort.shop.Shop;

public class ShopPreview {
    public static void main(String[] args) {
        var c = Shop.build();
        c.forEach((x,y,z,id) -> System.out.println((137-x)+" "+(80+y)+" "+(247-z)+" "+id.substring(10)));
    }
}
