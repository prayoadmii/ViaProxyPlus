/*
 * This file is part of ViaProxy - https://github.com/RaphiMC/ViaProxy
 * Copyright (C) 2021-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License
 * as published by the Free Software Foundation, either version 3 of the License,
 * or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package git.prayoadmii.viaproxyplus.ui.impl;

import git.prayoadmii.viaproxyplus.ViaProxy;
import git.prayoadmii.viaproxyplus.saves.impl.ServerEntry;
import git.prayoadmii.viaproxyplus.ui.I18n;
import git.prayoadmii.viaproxyplus.ui.SoundManager;
import git.prayoadmii.viaproxyplus.ui.UITab;
import git.prayoadmii.viaproxyplus.ui.ViaProxyWindow;
import git.prayoadmii.viaproxyplus.util.logging.Logger;
import net.lenni0451.commons.swing.GBC;
import net.lenni0451.mcping.MCPing;
import net.lenni0451.mcping.pings.sockets.impl.factories.SocketChannelSocketFactory;

import javax.swing.*;
import javax.swing.TransferHandler.TransferSupport;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static git.prayoadmii.viaproxyplus.ui.ViaProxyWindow.BODY_BLOCK_PADDING;
import static git.prayoadmii.viaproxyplus.ui.ViaProxyWindow.BORDER_PADDING;

public class ServersListTab extends UITab {

    private JList<ServerEntry> serversList;
    private JButton refreshButton;
    private JButton editButton;
    private JButton deleteButton;
    private JButton useButton;

    public ServersListTab(final ViaProxyWindow frame) {
        super(frame, "servers_list");
    }

    @Override
    protected void init(final JPanel contentPane) {
        final JPanel body = new JPanel(new GridBagLayout());
        int gridy = 0;
        {
            final JLabel instructions = new JLabel("<html><p>" + I18n.get("tab.servers_list.description") + "</p></html>");
            GBC.create(body).grid(0, gridy++).weightx(1).insets(BORDER_PADDING, BORDER_PADDING, 0, BORDER_PADDING).fill(GBC.HORIZONTAL).add(instructions);

            final DefaultListModel<ServerEntry> model = new DefaultListModel<>();
            this.serversList = new JList<>(model);
            this.serversList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            this.serversList.setDragEnabled(true);
            this.serversList.setDropMode(DropMode.INSERT);
            this.serversList.setTransferHandler(new ServerTransferHandler());
            this.serversList.setCellRenderer(new ServerRenderer());
            this.serversList.addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(final MouseEvent event) {
                    if (SwingUtilities.isRightMouseButton(event)) {
                        final int index = ServersListTab.this.serversList.locationToIndex(event.getPoint());
                        if (index >= 0 && ServersListTab.this.serversList.getCellBounds(index, index).contains(event.getPoint())) {
                            ServersListTab.this.serversList.setSelectedIndex(index);
                        } else {
                            ServersListTab.this.serversList.clearSelection();
                        }
                    }
                }

                @Override
                public void mouseReleased(final MouseEvent event) {
                    if (SwingUtilities.isLeftMouseButton(event) && ServersListTab.this.serversList.locationToIndex(event.getPoint()) != -1) {
                        SoundManager.playClick();
                    }
                }
            });
            this.serversList.setComponentPopupMenu(this.createContextMenu());

            final JScrollPane scrollPane = new JScrollPane(this.serversList);
            GBC.create(body).grid(0, gridy++).weight(1, 1).insets(BODY_BLOCK_PADDING, BORDER_PADDING, 0, BORDER_PADDING).fill(GBC.BOTH).add(scrollPane);
        }
        {
            final JPanel actions = new JPanel(new GridLayout(2, 1, 0, BORDER_PADDING));
            final JPanel firstRow = new JPanel(new GridLayout(1, 2, BORDER_PADDING, 0));
            final JButton addButton = new JButton(I18n.get("tab.servers_list.add"));
            addButton.addActionListener(event -> this.addServer());
            firstRow.add(addButton);

            this.refreshButton = new JButton(I18n.get("tab.servers_list.refresh"));
            this.refreshButton.addActionListener(event -> this.refreshServers());
            firstRow.add(this.refreshButton);
            actions.add(firstRow);

            final JPanel secondRow = new JPanel(new GridLayout(1, 3, BORDER_PADDING, 0));
            this.editButton = new JButton(I18n.get("tab.servers_list.edit"));
            editButton.addActionListener(event -> this.editSelectedServer());
            secondRow.add(editButton);

            this.deleteButton = new JButton(I18n.get("tab.servers_list.delete"));
            deleteButton.addActionListener(event -> this.deleteSelectedServer());
            secondRow.add(deleteButton);

            this.useButton = new JButton(I18n.get("tab.servers_list.use"));
            useButton.addActionListener(event -> this.useSelectedServer());
            secondRow.add(useButton);
            actions.add(secondRow);

            this.serversList.addListSelectionListener(event -> this.updateButtonState());
            this.updateButtonState();
            GBC.create(body).grid(0, gridy).weightx(1).insets(BODY_BLOCK_PADDING, BORDER_PADDING, BORDER_PADDING, BORDER_PADDING).fill(GBC.HORIZONTAL).add(actions);
        }

        contentPane.setLayout(new BorderLayout());
        contentPane.add(body, BorderLayout.CENTER);

        ViaProxy.getSaveManager().serversSave.getServers().forEach(((DefaultListModel<ServerEntry>) this.serversList.getModel())::addElement);
    }

    private JPopupMenu createContextMenu() {
        final JPopupMenu menu = new JPopupMenu();
        final JMenuItem useItem = new JMenuItem(I18n.get("tab.servers_list.use"));
        useItem.addActionListener(event -> this.useSelectedServer());
        menu.add(useItem);
        final JMenuItem editItem = new JMenuItem(I18n.get("tab.servers_list.edit"));
        editItem.addActionListener(event -> this.editSelectedServer());
        menu.add(editItem);
        final JMenuItem deleteItem = new JMenuItem(I18n.get("tab.servers_list.delete"));
        deleteItem.addActionListener(event -> this.deleteSelectedServer());
        menu.add(deleteItem);
        return menu;
    }

    private void updateButtonState() {
        final boolean hasSelection = this.serversList.getSelectedIndex() != -1;
        this.editButton.setEnabled(hasSelection);
        this.deleteButton.setEnabled(hasSelection);
        this.useButton.setEnabled(hasSelection);
    }

    private void addServer() {
        final ServerEntry server = this.showServerEditor(null);
        if (server == null) return;
        try {
            ViaProxy.getSaveManager().serversSave.addServer(server);
            ((DefaultListModel<ServerEntry>) this.serversList.getModel()).addElement(server);
            this.serversList.setSelectedValue(server, true);
        } catch (IOException e) {
            this.showSaveError(e);
        }
    }

    private void editSelectedServer() {
        final int index = this.serversList.getSelectedIndex();
        if (index < 0) return;
        final ServerEntry existing = this.serversList.getModel().getElementAt(index);
        final ServerEntry edited = this.showServerEditor(existing);
        if (edited == null) return;

        try {
            ViaProxy.getSaveManager().serversSave.updateServer(index, edited);
            ((DefaultListModel<ServerEntry>) this.serversList.getModel()).set(index, edited);
            this.serversList.setSelectedIndex(index);
        } catch (IOException e) {
            this.showSaveError(e);
        }
    }

    private ServerEntry showServerEditor(final ServerEntry existing) {
        final JTextField nameField = new JTextField(existing == null ? "" : existing.getName(), 24);
        final JTextField addressField = new JTextField(existing == null ? "" : existing.getAddress(), 24);
        final JPanel fields = new JPanel(new GridLayout(2, 2, BORDER_PADDING, BORDER_PADDING));
        fields.add(new JLabel(I18n.get("tab.servers_list.name.label")));
        fields.add(nameField);
        fields.add(new JLabel(I18n.get("tab.servers_list.address.label")));
        fields.add(addressField);

        while (true) {
            final int result = JOptionPane.showConfirmDialog(
                    this.viaProxyWindow,
                    fields,
                    I18n.get(existing == null ? "tab.servers_list.add" : "tab.servers_list.edit"),
                    JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE
            );
            if (result != JOptionPane.OK_OPTION) return null;

            final String name = nameField.getText().trim();
            final String address = addressField.getText().trim();
            if (name.isEmpty() || address.isEmpty()) {
                ViaProxyWindow.showError(I18n.get("tab.servers_list.error.required"));
                continue;
            }
            try {
                MCPing.pingModern().address(address);
            } catch (IllegalArgumentException e) {
                ViaProxyWindow.showError(I18n.get("tab.servers_list.error.invalid_address"));
                continue;
            }

            final ServerEntry server = existing == null
                    ? new ServerEntry(name, address)
                    : new ServerEntry(name, existing.getAddress(), existing.getIconData(), existing.acceptsTextures(), existing.isHidden(), existing.getAcceptedCodeOfConduct(), existing.preventsChatReports());
            if (existing != null && existing.getAddress().equals(address)) server.setMotd(existing.getMotd());
            server.setAddress(address);
            return server;
        }
    }

    private void deleteSelectedServer() {
        final int index = this.serversList.getSelectedIndex();
        if (index < 0) return;
        final DefaultListModel<ServerEntry> model = (DefaultListModel<ServerEntry>) this.serversList.getModel();
        try {
            ViaProxy.getSaveManager().serversSave.removeServer(index);
            model.remove(index);
            if (!model.isEmpty()) this.serversList.setSelectedIndex(Math.min(index, model.getSize() - 1));
        } catch (IOException e) {
            this.showSaveError(e);
        }
    }

    private void useSelectedServer() {
        final int index = this.serversList.getSelectedIndex();
        if (index < 0) return;
        this.viaProxyWindow.generalTab.serverAddress.setText(this.serversList.getModel().getElementAt(index).getAddress());
        this.viaProxyWindow.contentPane.setSelectedIndex(this.viaProxyWindow.contentPane.indexOfTab(this.viaProxyWindow.generalTab.getName()));
    }

    public void addCurrentServer(final String name) {
        final String address = this.viaProxyWindow.generalTab.serverAddress.getText().trim();
        if (address.isEmpty()) {
            ViaProxyWindow.showError(I18n.get("tab.servers_list.error.invalid_address"));
            return;
        }
        try {
            MCPing.pingModern().address(address);
            final ServerEntry server = new ServerEntry(name, address);
            ViaProxy.getSaveManager().serversSave.addServer(server);
            ((DefaultListModel<ServerEntry>) this.serversList.getModel()).addElement(server);
            this.serversList.setSelectedValue(server, true);
            this.viaProxyWindow.contentPane.setSelectedIndex(this.viaProxyWindow.contentPane.indexOfTab(this.getName()));
        } catch (IllegalArgumentException e) {
            ViaProxyWindow.showError(I18n.get("tab.servers_list.error.invalid_address"));
        } catch (IOException e) {
            this.showSaveError(e);
        }
    }

    private void refreshServers() {
        if (this.serversList.getModel().getSize() == 0) return;
        this.refreshButton.setEnabled(false);

        final CompletableFuture<?>[] updates = new CompletableFuture<?>[this.serversList.getModel().getSize()];
        final ExecutorService executor = Executors.newFixedThreadPool(Math.min(4, updates.length), runnable -> {
            final Thread thread = new Thread(runnable, "Server List Status Ping");
            thread.setDaemon(true);
            return thread;
        });
        for (int i = 0; i < updates.length; i++) {
            final ServerEntry server = this.serversList.getModel().getElementAt(i);
            final CompletableFuture<Void> update = new CompletableFuture<>();
            try {
                CompletableFuture.supplyAsync(() -> MCPing.pingModern()
                                .tcpSocketFactory(new SocketChannelSocketFactory())
                                .address(server.getAddress())
                                .timeout(ViaProxy.getConfig().getBackend().getConnectTimeout(), ViaProxy.getConfig().getBackend().getConnectTimeout())
                                .getSync(), executor)
                        .whenComplete((response, error) -> SwingUtilities.invokeLater(() -> {
                            try {
                                if (error != null) {
                                    Logger.LOGGER.warn("Failed to refresh server status for {}", server.getAddress(), error);
                                    server.setMotd(I18n.get("tab.servers_list.ping_failed"));
                                } else {
                                    server.setMotd(response.getMotd());
                                    server.setIconData(response.favicon);
                                }
                                this.serversList.repaint();
                            } finally {
                                update.complete(null);
                            }
                        }));
            } catch (RuntimeException error) {
                Logger.LOGGER.warn("Failed to start status ping for {}", server.getAddress(), error);
                server.setMotd(I18n.get("tab.servers_list.ping_failed"));
                update.complete(null);
            }
            updates[i] = update;
        }

        CompletableFuture.allOf(updates).whenComplete((ignored, error) -> SwingUtilities.invokeLater(() -> {
            executor.shutdown();
            try {
                ViaProxy.getSaveManager().serversSave.save();
            } catch (IOException e) {
                this.showSaveError(e);
            } finally {
                this.refreshButton.setEnabled(true);
            }
        }));
    }

    private void moveServer(final int fromIndex, final int toIndex) {
        final DefaultListModel<ServerEntry> model = (DefaultListModel<ServerEntry>) this.serversList.getModel();
        if (fromIndex < 0 || fromIndex >= model.getSize() || toIndex < 0 || toIndex >= model.getSize() || fromIndex == toIndex) return;
        try {
            ViaProxy.getSaveManager().serversSave.moveServer(fromIndex, toIndex);
            final ServerEntry server = model.remove(fromIndex);
            model.add(toIndex, server);
            this.serversList.setSelectedIndex(toIndex);
        } catch (IOException e) {
            this.showSaveError(e);
        }
    }

    private void importFiles(final List<?> files) throws IOException {
        final DefaultListModel<ServerEntry> model = (DefaultListModel<ServerEntry>) this.serversList.getModel();
        final List<ServerEntry> importedServers = new ArrayList<>();
        for (Object file : files) {
            if (!(file instanceof java.io.File selectedFile)) continue;
            importedServers.addAll(ViaProxy.getSaveManager().serversSave.importServers(selectedFile.toPath()));
        }
        if (importedServers.isEmpty()) return;
        ViaProxy.getSaveManager().serversSave.addServers(importedServers);
        importedServers.forEach(model::addElement);
        this.serversList.setSelectedIndex(model.getSize() - 1);
    }

    private void showSaveError(final IOException error) {
        Logger.LOGGER.error("Failed to save servers.dat", error);
        ViaProxyWindow.showError(I18n.get("tab.servers_list.error.save", error.getMessage()));
    }

    private static String escapeHtml(final String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    private final class ServerRenderer extends DefaultListCellRenderer {

        @Override
        public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index, final boolean isSelected, final boolean cellHasFocus) {
            final JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            final ServerEntry server = (ServerEntry) value;
            final String motd = server.getMotd().isBlank() ? server.getAddress() : server.getMotd();
            label.setText("<html><b>" + escapeHtml(server.getName()) + "</b><br>" + escapeHtml(motd).replace("\n", "<br>") + "</html>");
            label.setIcon(server.getIcon());
            label.setIconTextGap(BORDER_PADDING);
            label.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
            return label;
        }
    }

    private final class ServerTransferHandler extends TransferHandler {

        private final DataFlavor indexFlavor = new DataFlavor(Integer.class, "Server index");

        @Override
        protected Transferable createTransferable(final JComponent component) {
            final int index = ServersListTab.this.serversList.getSelectedIndex();
            return new Transferable() {
                @Override
                public DataFlavor[] getTransferDataFlavors() {
                    return new DataFlavor[]{ServerTransferHandler.this.indexFlavor};
                }

                @Override
                public boolean isDataFlavorSupported(final DataFlavor flavor) {
                    return ServerTransferHandler.this.indexFlavor.equals(flavor);
                }

                @Override
                public Object getTransferData(final DataFlavor flavor) throws UnsupportedFlavorException {
                    if (!this.isDataFlavorSupported(flavor)) throw new UnsupportedFlavorException(flavor);
                    return index;
                }
            };
        }

        @Override
        public int getSourceActions(final JComponent component) {
            return MOVE;
        }

        @Override
        public boolean canImport(final TransferSupport support) {
            return support.isDrop() && (support.isDataFlavorSupported(this.indexFlavor) || support.isDataFlavorSupported(DataFlavor.javaFileListFlavor));
        }

        @Override
        public boolean importData(final TransferSupport support) {
            if (!this.canImport(support)) return false;
            try {
                if (support.isDataFlavorSupported(this.indexFlavor)) {
                    final int fromIndex = (Integer) support.getTransferable().getTransferData(this.indexFlavor);
                    int toIndex = ((JList.DropLocation) support.getDropLocation()).getIndex();
                    if (toIndex > fromIndex) toIndex--;
                    ServersListTab.this.moveServer(fromIndex, toIndex);
                } else {
                    ServersListTab.this.importFiles((List<?>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor));
                }
                return true;
            } catch (UnsupportedFlavorException | IOException | RuntimeException e) {
                Logger.LOGGER.error("Failed to import Minecraft server list", e);
                ViaProxyWindow.showError(I18n.get("tab.servers_list.error.import", e.getMessage()));
                return false;
            }
        }

    }

}
