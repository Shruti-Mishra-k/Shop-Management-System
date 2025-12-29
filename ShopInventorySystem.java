import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class ShopInventorySystem {
    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch(Exception ignored){}
        SwingUtilities.invokeLater(() -> {
            InventoryManager manager = new InventoryManager();
            try { manager.loadFromCSV("shop_data.csv"); } catch(IOException ignored){}
            new ShopFrame(manager).setVisible(true);
        });
    }
}

/* -------------------- Item Model -------------------- */
abstract class Item implements Serializable {
    private String id, name;
    private double price;
    private int quantity;

    public Item(String id, String name, double price, int quantity){
        this.id = id; this.name = name; this.price = price; this.quantity = quantity;
    }

    public String getId(){return id;}
    public void setId(String id){this.id=id;}
    public String getName(){return name;}
    public void setName(String name){this.name=name;}
    public double getPrice(){return price;}
    public void setPrice(double price){this.price=price;}
    public int getQuantity(){return quantity;}
    public void setQuantity(int quantity){this.quantity=quantity;}

    public String displayPrice(){return new DecimalFormat("#.00").format(price);}
    public abstract String toCSV();
}

/* -------------------- Perishable Item -------------------- */
class PerishableItem extends Item {
    private String expiryDate;
    public PerishableItem(String id,String name,double price,int quantity,String expiryDate){
        super(id,name,price,quantity); this.expiryDate=expiryDate;
    }
    public String getExpiryDate(){return expiryDate;}
    public void setExpiryDate(String expiryDate){this.expiryDate=expiryDate;}
    @Override
    public String toCSV(){ return String.join(",", getId(), "Perishable", getName(), String.valueOf(getPrice()), String.valueOf(getQuantity()), expiryDate); }
}

/* -------------------- Non-Perishable Item -------------------- */
class NonPerishableItem extends Item {
    private String category;
    public NonPerishableItem(String id,String name,double price,int quantity,String category){
        super(id,name,price,quantity); this.category=category;
    }
    public String getCategory(){return category;}
    public void setCategory(String category){this.category=category;}
    @Override
    public String toCSV(){ return String.join(",", getId(), "NonPerishable", getName(), String.valueOf(getPrice()), String.valueOf(getQuantity()), category); }
}

/* -------------------- Inventory Manager -------------------- */
class InventoryManager {
    private final List<Item> items = new ArrayList<>();
    public List<Item> listAll(){return new ArrayList<>(items);}
    public void add(Item i){items.add(i);}
    public void remove(Item i){items.remove(i);}
    public void update(Item oldItem, Item newItem){int idx=items.indexOf(oldItem); if(idx>=0) items.set(idx,newItem);}
    public List<Item> search(String text){
        String q = text==null?"":text.trim().toLowerCase();
        return items.stream().filter(i->i.getId().toLowerCase().contains(q)||i.getName().toLowerCase().contains(q)).collect(Collectors.toList());
    }
    public void saveToCSV(String filename) throws IOException{
        List<String> lines=new ArrayList<>();
        for(Item i: items) lines.add(i.toCSV());
        Files.write(Path.of(filename), lines);
    }
    public void loadFromCSV(String filename) throws IOException{
        Path p=Path.of(filename); if(!Files.exists(p)) return;
        List<String> lines = Files.readAllLines(p); items.clear();
        for(String line: lines){
            String[] parts = line.split(",", -1);
            if(parts.length<6) continue;
            String id=parts[0], type=parts[1], name=parts[2];
            double price=Double.parseDouble(parts[3]);
            int qty=Integer.parseInt(parts[4]);
            if(type.equals("Perishable")) items.add(new PerishableItem(id,name,price,qty,parts[5]));
            else items.add(new NonPerishableItem(id,name,price,qty,parts[5]));
        }
    }
}

/* -------------------- Table Model -------------------- */
class ItemTableModel extends AbstractTableModel {
    private final String[] cols={"ID","Type","Name","Price","Qty","Extra"};
    private List<Item> data=new ArrayList<>();
    public void setData(List<Item> list){data=new ArrayList<>(list); fireTableDataChanged();}
    public Item getAt(int row){return data.get(row);}
    @Override public int getRowCount(){return data.size();}
    @Override public int getColumnCount(){return cols.length;}
    @Override public String getColumnName(int col){return cols[col];}
    @Override public Object getValueAt(int row, int col){
        Item i=data.get(row);
        switch(col){
            case 0: return i.getId();
            case 1: return (i instanceof PerishableItem)?"Perishable":"NonPerishable";
            case 2: return i.getName();
            case 3: return i.displayPrice();
            case 4: return i.getQuantity();
            case 5:
                if(i instanceof PerishableItem) return "Expiry: "+((PerishableItem)i).getExpiryDate();
                if(i instanceof NonPerishableItem) return "Category: "+((NonPerishableItem)i).getCategory();
                return "";
            default: return "";
        }
    }
}

/* -------------------- Swing Frame -------------------- */
class ShopFrame extends JFrame {
    private final InventoryManager manager;
    private final ItemTableModel tableModel=new ItemTableModel();
    private final JTable table=new JTable(tableModel);
    private final TableRowSorter<ItemTableModel> sorter=new TableRowSorter<>(tableModel);
    private final JTextField tfSearch=new JTextField(20);

    public ShopFrame(InventoryManager manager){
        this.manager=manager;
        setTitle("Shop Inventory Management");
        setSize(900,600);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setLocationRelativeTo(null);
        initUI();
        refreshTable();
    }

    private void initUI(){
        setLayout(new BorderLayout());

        // Toolbar
        JToolBar tool = new JToolBar(); tool.setFloatable(false);
        JButton btnAdd=new JButton("Add"), btnEdit=new JButton("Edit"), btnDelete=new JButton("Delete"), btnExport=new JButton("Export CSV"), btnImport=new JButton("Import CSV");
        tool.add(btnAdd); tool.add(btnEdit); tool.add(btnDelete); tool.addSeparator(); tool.add(new JLabel("Search:")); tool.add(tfSearch); tool.addSeparator(); tool.add(btnImport); tool.add(btnExport);
        add(tool, BorderLayout.NORTH);

        // Table
        table.setRowHeight(30); table.setFillsViewportHeight(true); table.setAutoCreateRowSorter(true); table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); table.setRowSorter(sorter);
        add(new JScrollPane(table), BorderLayout.CENTER);

        // Actions
        btnAdd.addActionListener(e->openEditor(null));
        btnEdit.addActionListener(e->{
            int r=table.getSelectedRow(); if(r==-1){JOptionPane.showMessageDialog(this,"Select row to edit."); return;}
            openEditor(tableModel.getAt(table.convertRowIndexToModel(r)));
        });
        btnDelete.addActionListener(e->{
            int r=table.getSelectedRow(); if(r==-1){JOptionPane.showMessageDialog(this,"Select row to delete."); return;}
            Item i=tableModel.getAt(table.convertRowIndexToModel(r));
            if(JOptionPane.showConfirmDialog(this,"Delete "+i.getName()+"?","Confirm",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION){
                manager.remove(i); refreshTable();
            }
        });
        btnExport.addActionListener(e->{try{manager.saveToCSV("shop_data.csv"); JOptionPane.showMessageDialog(this,"Exported.");}catch(Exception ex){JOptionPane.showMessageDialog(this,"Failed: "+ex.getMessage());}});
        btnImport.addActionListener(e->{try{manager.loadFromCSV("shop_data.csv"); refreshTable();}catch(Exception ex){JOptionPane.showMessageDialog(this,"Failed: "+ex.getMessage());}});

        tfSearch.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
            public void insertUpdate(javax.swing.event.DocumentEvent e){update();}
            public void removeUpdate(javax.swing.event.DocumentEvent e){update();}
            public void changedUpdate(javax.swing.event.DocumentEvent e){update();}
            private void update(){String t=tfSearch.getText().trim(); sorter.setRowFilter(t.isEmpty()?null:RowFilter.regexFilter("(?i)"+t));}
        });

        addWindowListener(new WindowAdapter(){
            public void windowClosing(WindowEvent e){
                int res=JOptionPane.showConfirmDialog(ShopFrame.this,"Save before exit?","Exit",JOptionPane.YES_NO_CANCEL_OPTION);
                if(res==JOptionPane.CANCEL_OPTION) return;
                if(res==JOptionPane.YES_OPTION){try{manager.saveToCSV("shop_data.csv");}catch(Exception ignored){}}
                dispose(); System.exit(0);
            }
        });
    }

    private void openEditor(Item existing){
        ItemEditorDialog dlg=new ItemEditorDialog(this, existing);
        dlg.setVisible(true);
        if(dlg.isSaved()){
            Item i=dlg.getItem();
            if(existing==null) manager.add(i); else manager.update(existing,i);
            refreshTable();
        }
    }

    private void refreshTable(){tableModel.setData(manager.listAll());}
}

/* -------------------- Item Editor Dialog -------------------- */
class ItemEditorDialog extends JDialog {
    private boolean saved=false;
    private Item item;

    private JTextField tfId=new JTextField(20), tfName=new JTextField(20), tfPrice=new JTextField(10), tfQty=new JTextField(5), tfExtra=new JTextField(20);
    private JRadioButton rbPerishable=new JRadioButton("Perishable"), rbNonPerishable=new JRadioButton("Non-Perishable");

    public ItemEditorDialog(Frame owner, Item existing){
        super(owner,true);
        setTitle(existing==null?"Add Item":"Edit Item");
        setSize(400,350); setLocationRelativeTo(owner);
        item=existing;
        initUI(); if(existing!=null) populate(existing);
    }

    private void initUI(){
        JPanel main=new JPanel(new BorderLayout());
        JPanel form=new JPanel(); form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS)); form.setBorder(new EmptyBorder(10,10,10,10));
        form.add(labeled(tfId,"ID:")); form.add(labeled(tfName,"Name:")); form.add(labeled(tfPrice,"Price:")); form.add(labeled(tfQty,"Quantity:"));

        ButtonGroup bg=new ButtonGroup(); bg.add(rbPerishable); bg.add(rbNonPerishable); rbPerishable.setSelected(true);
        JPanel typePanel=new JPanel(new FlowLayout(FlowLayout.LEFT)); typePanel.add(rbPerishable); typePanel.add(rbNonPerishable); form.add(typePanel);
        form.add(labeled(tfExtra,"Expiry/Category:"));
        main.add(form,BorderLayout.CENTER);

        JPanel bottom=new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton btnSave=new JButton("Save"), btnCancel=new JButton("Cancel"); bottom.add(btnSave); bottom.add(btnCancel); main.add(bottom,BorderLayout.SOUTH);
        setContentPane(main);

        btnSave.addActionListener(e->onSave()); btnCancel.addActionListener(e->{saved=false; dispose();});
    }

    private JPanel labeled(JComponent c, String label){JPanel p=new JPanel(new FlowLayout(FlowLayout.LEFT)); p.add(new JLabel(label)); p.add(c); return p;}

    private void populate(Item i){
        tfId.setText(i.getId()); tfName.setText(i.getName()); tfPrice.setText(String.valueOf(i.getPrice())); tfQty.setText(String.valueOf(i.getQuantity()));
        if(i instanceof PerishableItem){ rbPerishable.setSelected(true); tfExtra.setText(((PerishableItem)i).getExpiryDate());}
        else { rbNonPerishable.setSelected(true); tfExtra.setText(((NonPerishableItem)i).getCategory());}
    }

    private void onSave(){
        String id=tfId.getText().trim(), name=tfName.getText().trim(), sp=tfPrice.getText().trim(), sq=tfQty.getText().trim(), extra=tfExtra.getText().trim();
        if(id.isEmpty()||name.isEmpty()||sp.isEmpty()||sq.isEmpty()||extra.isEmpty()){JOptionPane.showMessageDialog(this,"Fill all fields."); return;}
        double price; int qty;
        try{ price=Double.parseDouble(sp); qty=Integer.parseInt(sq);}catch(Exception ex){JOptionPane.showMessageDialog(this,"Price must be number, Qty integer."); return;}
        if(rbPerishable.isSelected()) item=new PerishableItem(id,name,price,qty,extra);
        else item=new NonPerishableItem(id,name,price,qty,extra);
        saved=true; dispose();
    }

    public boolean isSaved(){return saved;}
    public Item getItem(){return item;}
}
