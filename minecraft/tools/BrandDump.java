import ro.nibiru.core.gen.resort.brands.Brands;

/** World-space export for the independent layout checker and isometric previews. */
public class BrandDump {
    public static void main(String[] args) {
        Brands.build().forEach((x,h,d,id) ->
            System.out.println((172-x)+"\t"+(80+h)+"\t"+(336-d)+"\t"+id.substring(10)));
    }
}
